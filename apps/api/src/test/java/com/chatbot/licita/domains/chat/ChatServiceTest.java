package com.chatbot.licita.domains.chat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatServiceTest {

    private final ChatClient titleChatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
    private final ChatService chatService = new ChatService(null, null, titleChatClient);

    @Test
    void keepsTheTitleThatFits() {
        assertEquals("O que é adesão a ata", titleOf(" O que é adesão a ata\n"));
    }

    @Test
    void cutsTheTitleThatDoesNotFit() {
        assertEquals("a".repeat(80), titleOf("a".repeat(200)));
    }

    private String titleOf(String written) {
        when(titleChatClient.prompt().user("oq é adesao a ata").call().content()).thenReturn(written);

        return chatService.generateTitle("oq é adesao a ata");
    }

}
