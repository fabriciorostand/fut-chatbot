package com.chatbot.bula.configs.ai.model;

import com.google.genai.Client;
import io.micrometer.observation.ObservationRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatProperties;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.ai.model.google.genai.autoconfigure.chat.GoogleGenAiChatProperties;
import org.springframework.ai.model.google.genai.autoconfigure.chat.GoogleGenAiConnectionProperties;
import org.springframework.ai.model.ollama.autoconfigure.OllamaChatProperties;
import org.springframework.ai.model.ollama.autoconfigure.OllamaInitializationProperties;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatProperties;
import org.springframework.ai.model.openai.autoconfigure.OpenAiCommonProperties;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.management.ModelManagementOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ChatModels {

    private final Map<String, ChatModel> created = new HashMap<>();

    private final ObservationRegistry observationRegistry;
    private final OllamaApi ollamaApi;
    private final OllamaChatProperties ollamaChatProperties;
    private final OllamaInitializationProperties ollamaInitializationProperties;
    private final OpenAiCommonProperties openAiProperties;
    private final OpenAiChatProperties openAiChatProperties;
    private final OpenAiCommonProperties groqProperties;
    private final OpenAiChatProperties groqChatProperties;
    private final OpenAiCommonProperties openRouterProperties;
    private final OpenAiChatProperties openRouterChatProperties;
    private final AnthropicConnectionProperties anthropicConnectionProperties;
    private final AnthropicChatProperties anthropicChatProperties;
    private final GoogleGenAiConnectionProperties geminiConnectionProperties;
    private final GoogleGenAiChatProperties geminiChatProperties;

    public ChatModel of(LlmCallSettings settings) {
        return created.computeIfAbsent(settings.provider() + "/" + settings.model(), key -> create(settings));
    }

    private ChatModel create(LlmCallSettings settings) {
        return switch (settings.provider()) {
            case OLLAMA -> ollama(settings.model());
            case OPENAI -> openAi(openAiProperties, openAiChatProperties, settings.model());
            case GROQ -> openAi(groqProperties, groqChatProperties, settings.model());
            case OPENROUTER -> openAi(openRouterProperties, openRouterChatProperties, settings.model());
            case ANTHROPIC -> anthropic(settings.model());
            case GEMINI -> gemini(settings.model());
        };
    }

    private ChatModel ollama(String model) {
        ModelManagementOptions modelManagement = new ModelManagementOptions(
                ollamaInitializationProperties.getPullModelStrategy(),
                List.of(),
                ollamaInitializationProperties.getTimeout(),
                ollamaInitializationProperties.getMaxRetries()
        );

        return OllamaChatModel.builder()
                .ollamaApi(ollamaApi)
                .options(ollamaChatProperties.toOptions()
                        .mutate()
                        .model(model)
                        .build())
                .modelManagementOptions(modelManagement)
                .observationRegistry(observationRegistry)
                .build();
    }

    private ChatModel openAi(OpenAiCommonProperties connection, OpenAiChatProperties chat, String model) {
        return OpenAiChatModel.builder()
                .options(chat.toOptions()
                        .mutate()
                        .baseUrl(connection.getBaseUrl())
                        .apiKey(connection.getApiKey())
                        .timeout(connection.getTimeout())
                        .maxRetries(connection.getMaxRetries())
                        .model(model)
                        .build())
                .observationRegistry(observationRegistry)
                .build();
    }

    private ChatModel anthropic(String model) {
        return AnthropicChatModel.builder()
                .options(anthropicChatProperties.toOptions()
                        .mutate()
                        .apiKey(anthropicConnectionProperties.getApiKey())
                        .model(model)
                        .build())
                .observationRegistry(observationRegistry)
                .build();
    }

    private ChatModel gemini(String model) {
        Client client = Client.builder()
                .apiKey(geminiConnectionProperties.getApiKey())
                .build();

        return GoogleGenAiChatModel.builder()
                .genAiClient(client)
                .options(geminiChatProperties.toOptions()
                        .mutate()
                        .model(model)
                        .build())
                .observationRegistry(observationRegistry)
                .build();
    }

}
