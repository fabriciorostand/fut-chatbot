package com.chatbot.bula.configs.ai;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatAutoConfiguration;
import org.springframework.ai.model.google.genai.autoconfigure.chat.GoogleGenAiChatAutoConfiguration;
import org.springframework.ai.model.ollama.autoconfigure.OllamaApiAutoConfiguration;
import org.springframework.ai.model.ollama.autoconfigure.OllamaChatAutoConfiguration;
import org.springframework.ai.model.ollama.autoconfigure.OllamaEmbeddingAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ChatProviderTest {

    @ParameterizedTest
    @CsvSource({
            "ollama, OllamaChatModel, gemma3:4b",
            "openai, OpenAiChatModel, gpt-6-luna",
            "groq, OpenAiChatModel, openai/gpt-oss-120b",
            "anthropic, AnthropicChatModel, claude-haiku-5-5",
            "gemini, GoogleGenAiChatModel, gemini-3.8-flash"
    })
    void activatesOnlyTheChosenProvider(String provider, String chatModel, String model) {
        try (ConfigurableApplicationContext context = start("--ai.provider=" + provider, "--ai.model=" + model)) {
            ChatModel active = context.getBean(ChatModel.class);

            assertEquals(chatModel, active.getClass().getSimpleName());
            assertEquals(model, active.getOptions().getModel());
            assertInstanceOf(OllamaEmbeddingModel.class, context.getBean(EmbeddingModel.class));
        }
    }

    private ConfigurableApplicationContext start(String... arguments) {
        return new SpringApplicationBuilder(Providers.class)
                .web(WebApplicationType.NONE)
                .profiles("eval")
                .properties(
                        "OPENAI_API_KEY=test",
                        "GROQ_API_KEY=test",
                        "ANTHROPIC_API_KEY=test",
                        "GEMINI_API_KEY=test"
                )
                .run(arguments);
    }

    @ImportAutoConfiguration({
            ToolCallingAutoConfiguration.class,
            OllamaApiAutoConfiguration.class,
            OllamaChatAutoConfiguration.class,
            OllamaEmbeddingAutoConfiguration.class,
            OpenAiChatAutoConfiguration.class,
            OpenAiEmbeddingAutoConfiguration.class,
            AnthropicChatAutoConfiguration.class,
            GoogleGenAiChatAutoConfiguration.class
    })
    static class Providers {
    }

}
