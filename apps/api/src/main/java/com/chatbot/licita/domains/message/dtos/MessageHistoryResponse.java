package com.chatbot.licita.domains.message.dtos;

import com.chatbot.licita.domains.message.MessageSender;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageHistoryResponse(

        UUID id,
        MessageSender sender,
        String content,
        Instant sentAt,
        List<MessageFileResponse> files

) {
}
