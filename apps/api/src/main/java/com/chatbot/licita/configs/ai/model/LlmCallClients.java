package com.chatbot.licita.configs.ai.model;

import com.chatbot.licita.configs.langfuse.LlmCall;
import io.micrometer.observation.ObservationRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LlmCallClients {

    private final LlmCallProperties properties;
    private final ChatModels chatModels;
    private final ObservationRegistry observationRegistry;

    public ChatClient.Builder builderFor(LlmCall call) {
        LlmCallSettings settings = properties.settingsOf(call);

        return ChatClient.builder(chatModels.of(settings), observationRegistry, null, null)
                .defaultOptions(ChatOptions.builder()
                        .maxTokens(settings.maxTokens()))
                .defaultAdvisors(advisors -> advisors.param(LlmCall.PARAM, call));
    }

}
