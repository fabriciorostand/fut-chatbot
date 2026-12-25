package com.chatbot.licita.configs.ai;

import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

@Configuration
@EnableConfigurationProperties(InputGuardProperties.class)
public class InputGuardConfig {

    private static final String TOKENIZER = "tokenizer.json";
    private static final String MODEL = "onnx/model_quantized.onnx";

    @Value("classpath:ai/prompts/refusal.st")
    private Resource refusalPrompt;

    @Value("classpath:ai/prompts/blocked-message.st")
    private Resource blockedMessagePrompt;

    @Bean
    public HuggingFaceTokenizer inputGuardTokenizer(InputGuardProperties properties) throws IOException {
        System.setProperty("OPT_OUT_TRACKING", "true");
        Path tokenizer = downloadIfMissing(TOKENIZER, properties);

        return HuggingFaceTokenizer.newInstance(tokenizer, Map.of("truncation", "false"));
    }

    @Bean
    public OrtSession inputGuardSession(InputGuardProperties properties) throws IOException, OrtException {
        Path model = downloadIfMissing(MODEL, properties);

        return OrtEnvironment.getEnvironment()
                .createSession(model.toString());
    }

    @Bean
    public PromptTemplate blockedMessageTemplate() {
        String refusal = new PromptTemplate(refusalPrompt).render();

        return PromptTemplate.builder()
                .resource(blockedMessagePrompt)
                .variables(Map.of("refusal", refusal))
                .build();
    }

    private Path downloadIfMissing(String file, InputGuardProperties properties) throws IOException {
        Path path = properties.pathOf(file);

        if (Files.exists(path)) {
            return path;
        }

        Files.createDirectories(path.getParent());
        Path partial = Files.createTempFile(path.getParent(), "download", ".tmp");

        try (InputStream content = properties.addressOf(file).toURL().openStream()) {
            Files.copy(content, partial, StandardCopyOption.REPLACE_EXISTING);
        }

        return Files.move(partial, path);
    }

}
