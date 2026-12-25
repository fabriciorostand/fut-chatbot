package com.chatbot.licita.domains.assistant;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class Assistant {

    private final ChatClient assistantChatClient;
    private final PromptTemplate fileMessageTemplate;
    private final ChatBriefing chatBriefing;

    public Flux<String> answer(ChatRequestContext chatRequest, List<UploadedFileEntity> messageFiles, List<BiddingEntity> previousBiddings) {
        Map<String, Object> briefing = chatBriefing.of(chatRequest.getAvailableBiddings(), messageFiles, previousBiddings);

        return assistantChatClient.prompt()
                .system(system -> system.params(briefing))
                .user(messageOf(chatRequest, messageFiles))
                .advisors(advisors -> advisors.param(ChatMemory.CONVERSATION_ID, chatRequest.getChatId().toString()))
                .toolContext(chatRequest.toToolContext())
                .stream()
                .content();
    }

    private String messageOf(ChatRequestContext chatRequest, List<UploadedFileEntity> messageFiles) {
        if (!chatRequest.getQuestion().isBlank()) {
            return chatRequest.getQuestion();
        }

        String names = messageFiles.stream()
                .map(UploadedFileEntity::getName)
                .collect(Collectors.joining(", "));

        return fileMessageTemplate.render(Map.of("names", names));
    }

}
