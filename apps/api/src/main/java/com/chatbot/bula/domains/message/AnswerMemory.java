package com.chatbot.bula.domains.message;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AnswerMemory {

    private final ChatMemory chatMemory;

    public void remember(UUID chatId, String question, String answer) {
        List<Message> messages = List.of(new UserMessage(question), new AssistantMessage(answer));

        chatMemory.add(chatId.toString(), messages);
    }

}
