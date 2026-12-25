package com.chatbot.licita.controllers;

import com.chatbot.licita.domains.message.MessageService;
import com.chatbot.licita.domains.message.dtos.FirstMessageResult;
import com.chatbot.licita.domains.message.dtos.MessageRequest;
import com.chatbot.licita.exceptions.GlobalHandler;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import reactor.core.publisher.Flux;

import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MessageControllerTest {

    private final UUID chatId = UUID.randomUUID();

    private final MessageService messageService = mock(MessageService.class);

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new MessageController(messageService))
            .setControllerAdvice(new GlobalHandler())
            .build();

    @Test
    void acceptsMessageWithOnlyFiles() throws Exception {
        UUID fileId = UUID.randomUUID();
        when(messageService.sendMessage(any(), any())).thenReturn(Flux.empty());

        send("{\"fileIds\": [\"" + fileId + "\"]}").andExpect(status().isOk());

        verify(messageService).sendMessage(chatId, new MessageRequest("", Set.of(fileId)));
    }

    @Test
    void acceptsMessageWithOnlyText() throws Exception {
        when(messageService.sendMessage(any(), any())).thenReturn(Flux.empty());

        send("{\"message\": \"O que é pregão?\"}").andExpect(status().isOk());

        verify(messageService).sendMessage(chatId, new MessageRequest("O que é pregão?", Set.of()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"message\": \"  \"}", "{\"message\": \"\", \"fileIds\": []}"})
    void rejectsMessageWithoutTextAndFiles(String body) throws Exception {
        send(body).andExpect(status().isBadRequest());

        verifyNoInteractions(messageService);
    }

    @Test
    void acceptsMessageAtTheSizeLimit() throws Exception {
        when(messageService.sendMessage(any(), any())).thenReturn(Flux.empty());

        send("{\"message\": \"" + "a".repeat(8000) + "\"}").andExpect(status().isOk());
    }

    @Test
    void rejectsMessageOverTheSizeLimit() throws Exception {
        send("{\"message\": \"" + "a".repeat(8001) + "\"}").andExpect(status().isBadRequest());

        verifyNoInteractions(messageService);
    }

    @Test
    void returnsTheIdOfTheNewChat() throws Exception {
        when(messageService.sendFirstMessage(any())).thenReturn(new FirstMessageResult(chatId, Flux.empty()));

        sendFirst().andExpect(status().isOk())
                .andExpect(header().string("X-Chat-Id", chatId.toString()));
    }

    @Test
    void returnsNoChatIdWhenTheFirstMessageIsBlocked() throws Exception {
        when(messageService.sendFirstMessage(any())).thenReturn(new FirstMessageResult(null, Flux.empty()));

        sendFirst().andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Chat-Id"));
    }

    @Test
    void returnsNotFoundForUnknownFile() throws Exception {
        when(messageService.sendMessage(any(), any())).thenThrow(new EntityNotFoundException());

        send("{\"fileIds\": [\"" + UUID.randomUUID() + "\"]}").andExpect(status().isNotFound());
    }

    private ResultActions sendFirst() throws Exception {
        return mockMvc.perform(post("/api/chats/first-message")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\": \"O que é pregão?\"}"));
    }

    private ResultActions send(String body) throws Exception {
        return mockMvc.perform(post("/api/chats/{chatId}/messages", chatId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

}
