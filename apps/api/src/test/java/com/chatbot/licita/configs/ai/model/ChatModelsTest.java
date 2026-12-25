package com.chatbot.licita.configs.ai.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.ollama.autoconfigure.OllamaApiAutoConfiguration;
import org.springframework.ai.model.ollama.autoconfigure.OllamaEmbeddingAutoConfiguration;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.ollama.api.ThinkOption;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.micrometer.observation.autoconfigure.ObservationAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ChatModelsTest {

    @ParameterizedTest
    @CsvSource({
            "OLLAMA, OllamaChatModel, gemma3:4b",
            "OPENAI, OpenAiChatModel, gpt-6-luna",
            "GROQ, OpenAiChatModel, openai/gpt-oss-120b",
            "OPENROUTER, OpenAiChatModel, google/gemini-3.5-flash-lite",
            "ANTHROPIC, AnthropicChatModel, claude-haiku-5-5",
            "GEMINI, WholeTextGeminiChatModel, gemini-3.5-flash-lite"
    })
    void createsTheModelOfTheChosenProvider(AiProvider provider, String chatModel, String model) {
        try (ConfigurableApplicationContext context = start()) {
            ChatModels chatModels = context.getBean(ChatModels.class);
            ChatModel created = chatModels.of(new LlmCallSettings(provider, model, null, null, null));

            assertEquals(chatModel, created.getClass().getSimpleName());
            assertEquals(model, created.getOptions().getModel());
            assertSame(created, chatModels.of(new LlmCallSettings(provider, model, 100, null, null)));
        }
    }

    @Test
    void appliesTheTimeoutAndRetriesOfTheProvider() {
        try (ConfigurableApplicationContext context = start("openrouter.timeout=5m", "openrouter.max-retries=0")) {
            OpenAiChatOptions options = (OpenAiChatOptions) context.getBean(ChatModels.class)
                    .of(new LlmCallSettings(AiProvider.OPENROUTER, "google/gemini-3.8-flash", null, null, null))
                    .getOptions();

            assertEquals(Duration.ofMinutes(5), options.getTimeout());
            assertEquals(0, options.getMaxRetries());
        }
    }

    @Test
    void appliesTheReasoningEffortOfTheCall() {
        try (ConfigurableApplicationContext context = start("openrouter.chat.reasoning-effort=low")) {
            ChatModels chatModels = context.getBean(ChatModels.class);
            LlmCallSettings conducting = new LlmCallSettings(AiProvider.OPENROUTER, "qwen/qwen3.8-27b", null, "medium", null);
            LlmCallSettings reading = new LlmCallSettings(AiProvider.OPENROUTER, "qwen/qwen3.8-27b", null, null, null);

            assertEquals("medium", reasoningEffortOf(chatModels.of(conducting)));
            assertEquals("low", reasoningEffortOf(chatModels.of(reading)));
        }
    }

    @Test
    void appliesTheContextWindowAndReasoningEffortOfTheCallInOllama() {
        try (ConfigurableApplicationContext context = start("spring.ai.ollama.chat.num-ctx=8192")) {
            ChatModels chatModels = context.getBean(ChatModels.class);
            OllamaChatOptions conducting = ollamaOptionsOf(chatModels, "medium", 32768);
            OllamaChatOptions comparing = ollamaOptionsOf(chatModels, "none", 32768);
            OllamaChatOptions expanding = ollamaOptionsOf(chatModels, null, null);

            assertEquals(32768, conducting.getNumCtx());
            assertEquals(ThinkOption.ThinkLevel.MEDIUM, conducting.getThinkOption());
            assertEquals(ThinkOption.ThinkBoolean.DISABLED, comparing.getThinkOption());
            assertEquals(8192, expanding.getNumCtx());
            assertNull(expanding.getThinkOption());
        }
    }

    private OllamaChatOptions ollamaOptionsOf(ChatModels chatModels, String reasoningEffort, Integer contextWindow) {
        LlmCallSettings settings = new LlmCallSettings(AiProvider.OLLAMA, "qwen3.8:27b", null, reasoningEffort, contextWindow);

        return (OllamaChatOptions) chatModels.of(settings)
                .getOptions();
    }

    private String reasoningEffortOf(ChatModel chatModel) {
        return ((OpenAiChatOptions) chatModel.getOptions()).getReasoningEffort();
    }

    private ConfigurableApplicationContext start(String... properties) {
        return new SpringApplicationBuilder(Models.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "spring.config.name=none",
                        "spring.ai.ollama.init.pull-model-strategy=never",
                        "spring.ai.openai.api-key=test",
                        "groq.api-key=test",
                        "groq.base-url=https://api.groq.com/openai/v1",
                        "openrouter.api-key=test",
                        "openrouter.base-url=https://openrouter.ai/api/v1",
                        "spring.ai.anthropic.api-key=test",
                        "spring.ai.google.genai.api-key=test"
                )
                .properties(properties)
                .run();
    }

    @ImportAutoConfiguration({
            ObservationAutoConfiguration.class,
            OllamaApiAutoConfiguration.class,
            OllamaEmbeddingAutoConfiguration.class
    })
    @Import({ProviderPropertiesConfig.class, ChatModels.class})
    static class Models {
    }

}
