package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@Component
public class AnswerStream {

    public Flux<String> tokensOf(ChatClient.ChatClientRequestSpec prompt,
                                 ChatRequestContext context,
                                 Consumer<List<Document>> keepDocuments) {
        return prompt.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, context.getChatId().toString()))
                .stream()
                .chatClientResponse()
                .doOnNext(response -> keepDocuments.accept(documentsOf(response)))
                .map(this::tokenOf)
                .filter(token -> !token.isEmpty());
    }

    @SuppressWarnings("unchecked")
    private List<Document> documentsOf(ChatClientResponse response) {
        return (List<Document>) response.context()
                .getOrDefault(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT, List.of());
    }

    private String tokenOf(ChatClientResponse response) {
        return Optional.ofNullable(response.chatResponse())
                .map(ChatResponse::getResult)
                .map(Generation::getOutput)
                .map(AssistantMessage::getText)
                .orElse("");
    }

}
