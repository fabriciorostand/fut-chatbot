package com.chatbot.bula.domains.challenge;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ChallengeInterpreter {

    private static final int LAST_MESSAGES = 4;
    private static final int MESSAGE_LENGTH = 500;

    private final ChatClient challengeUnderstandingChatClient;
    private final PromptTemplate challengeUnderstandingTemplate;

    public UnderstoodChallenge understand(String question, List<Message> conversation) {
        return challengeUnderstandingChatClient.prompt()
                .user(challengeUnderstandingTemplate.render(Map.of("question", question, "conversation", describe(conversation))))
                .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .call()
                .entity(UnderstoodChallenge.class);
    }

    private String describe(List<Message> conversation) {
        if (conversation.isEmpty()) {
            return "nenhuma";
        }

        return conversation.stream()
                .skip(Math.max(0, conversation.size() - LAST_MESSAGES))
                .map(message -> (message.getMessageType() == MessageType.USER ? "Usuário: " : "Assistente: ") + beginningOf(message.getText()))
                .collect(Collectors.joining("\n"));
    }

    private String beginningOf(String text) {
        return text.substring(0, Math.min(text.length(), MESSAGE_LENGTH));
    }

}
