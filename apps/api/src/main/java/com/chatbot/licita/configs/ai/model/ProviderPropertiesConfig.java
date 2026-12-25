package com.chatbot.licita.configs.ai.model;

import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatProperties;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.ai.model.google.genai.autoconfigure.chat.GoogleGenAiChatProperties;
import org.springframework.ai.model.google.genai.autoconfigure.chat.GoogleGenAiConnectionProperties;
import org.springframework.ai.model.ollama.autoconfigure.OllamaChatProperties;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatProperties;
import org.springframework.ai.model.openai.autoconfigure.OpenAiCommonProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({
        OllamaChatProperties.class,
        AnthropicConnectionProperties.class,
        AnthropicChatProperties.class,
        GoogleGenAiConnectionProperties.class,
        GoogleGenAiChatProperties.class
})
public class ProviderPropertiesConfig {

    @Bean
    @ConfigurationProperties(prefix = "spring.ai.openai")
    public OpenAiCommonProperties openAiProperties() {
        return new OpenAiCommonProperties();
    }

    @Bean
    @ConfigurationProperties(prefix = "spring.ai.openai.chat")
    public OpenAiChatProperties openAiChatProperties() {
        return new OpenAiChatProperties();
    }

    @Bean
    @ConfigurationProperties(prefix = "groq")
    public OpenAiCommonProperties groqProperties() {
        return new OpenAiCommonProperties();
    }

    @Bean
    @ConfigurationProperties(prefix = "groq.chat")
    public OpenAiChatProperties groqChatProperties() {
        return new OpenAiChatProperties();
    }

    @Bean
    @ConfigurationProperties(prefix = "openrouter")
    public OpenAiCommonProperties openRouterProperties() {
        return new OpenAiCommonProperties();
    }

    @Bean
    @ConfigurationProperties(prefix = "openrouter.chat")
    public OpenAiChatProperties openRouterChatProperties() {
        return new OpenAiChatProperties();
    }

}
