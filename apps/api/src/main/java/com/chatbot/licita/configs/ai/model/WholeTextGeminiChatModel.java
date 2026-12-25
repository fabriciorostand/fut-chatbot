package com.chatbot.licita.configs.ai.model;

import com.google.genai.Client;
import com.google.genai.types.Candidate;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.retry.RetryUtils;

import java.util.List;
import java.util.stream.Collectors;

public class WholeTextGeminiChatModel extends GoogleGenAiChatModel {

    public WholeTextGeminiChatModel(Client client, GoogleGenAiChatOptions options, ObservationRegistry observationRegistry) {
        super(client, options, ToolCallingManager.builder().observationRegistry(observationRegistry).build(),
                RetryUtils.DEFAULT_RETRY_TEMPLATE, observationRegistry);
    }

    @Override
    protected List<Generation> responseCandidateToGeneration(Candidate candidate) {
        List<Generation> generations = super.responseCandidateToGeneration(candidate);
        Generation first = generations.get(0);
        String text = generations.stream()
                .map(Generation::getOutput)
                .filter(this::isAnswer)
                .map(AssistantMessage::getText)
                .collect(Collectors.joining());
        List<AssistantMessage.ToolCall> toolCalls = generations.stream()
                .map(Generation::getOutput)
                .flatMap(message -> message.getToolCalls().stream())
                .toList();
        AssistantMessage whole = AssistantMessage.builder()
                .content(text)
                .properties(first.getOutput().getMetadata())
                .toolCalls(toolCalls)
                .build();

        return List.of(new Generation(whole, first.getMetadata()));
    }

    private boolean isAnswer(AssistantMessage message) {
        return !Boolean.TRUE.equals(message.getMetadata().get(THOUGHT_METADATA_KEY));
    }

}
