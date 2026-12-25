package com.chatbot.licita.configs.ai.model;

import com.google.genai.Client;
import io.micrometer.observation.ObservationRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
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
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.ollama.api.ThinkOption;
import org.springframework.ai.ollama.management.ModelManagementOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ChatModels {

    private static final String NO_REASONING = "none";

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
        String key = "%s/%s/%s/%s".formatted(settings.provider(), settings.model(), settings.reasoningEffort(), settings.contextWindow());

        return created.computeIfAbsent(key, newKey -> create(settings));
    }

    private ChatModel create(LlmCallSettings settings) {
        return switch (settings.provider()) {
            case OLLAMA -> ollama(settings);
            case OPENAI -> openAi(openAiProperties, openAiChatProperties, settings);
            case GROQ -> openAi(groqProperties, groqChatProperties, settings);
            case OPENROUTER -> openAi(openRouterProperties, openRouterChatProperties, settings);
            case ANTHROPIC -> anthropic(settings.model());
            case GEMINI -> gemini(settings.model());
        };
    }

    private ChatModel ollama(LlmCallSettings settings) {
        ModelManagementOptions modelManagement = new ModelManagementOptions(
                ollamaInitializationProperties.getPullModelStrategy(),
                List.of(),
                ollamaInitializationProperties.getTimeout(),
                ollamaInitializationProperties.getMaxRetries()
        );

        return OllamaChatModel.builder()
                .ollamaApi(ollamaApi)
                .options(ollamaOptions(settings))
                .modelManagementOptions(modelManagement)
                .observationRegistry(observationRegistry)
                .build();
    }

    private OllamaChatOptions ollamaOptions(LlmCallSettings settings) {
        OllamaChatOptions defaults = ollamaChatProperties.toOptions();
        Integer contextWindow = Optional.ofNullable(settings.contextWindow())
                .orElse(defaults.getNumCtx());
        ThinkOption thinking = Optional.ofNullable(settings.reasoningEffort())
                .map(this::thinkingOf)
                .orElse(defaults.getThinkOption());

        return defaults.mutate()
                .model(settings.model())
                .numCtx(contextWindow)
                .thinkOption(thinking)
                .build();
    }

    private ThinkOption thinkingOf(String reasoningEffort) {
        if (reasoningEffort.equals(NO_REASONING)) {
            return ThinkOption.ThinkBoolean.DISABLED;
        }

        return new ThinkOption.ThinkLevel(reasoningEffort);
    }

    private ChatModel openAi(OpenAiCommonProperties connection, OpenAiChatProperties chat, LlmCallSettings settings) {
        String reasoningEffort = Optional.ofNullable(settings.reasoningEffort())
                .orElse(chat.getReasoningEffort());

        return OpenAiChatModel.builder()
                .options(chat.toOptions()
                        .mutate()
                        .baseUrl(connection.getBaseUrl())
                        .apiKey(connection.getApiKey())
                        .timeout(connection.getTimeout())
                        .maxRetries(connection.getMaxRetries())
                        .model(settings.model())
                        .reasoningEffort(reasoningEffort)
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

        GoogleGenAiChatOptions options = geminiChatProperties.toOptions()
                .mutate()
                .model(model)
                .build();

        return new WholeTextGeminiChatModel(client, options, observationRegistry);
    }

}
