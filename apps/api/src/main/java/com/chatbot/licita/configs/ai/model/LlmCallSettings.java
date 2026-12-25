package com.chatbot.licita.configs.ai.model;

public record LlmCallSettings(

        AiProvider provider,
        String model,
        Integer maxTokens,
        String reasoningEffort,
        Integer contextWindow

) {
}
