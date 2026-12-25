package com.chatbot.licita.domains.message.dtos;

import jakarta.validation.constraints.AssertTrue;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record MessageRequest(

        String message,
        Set<UUID> fileIds

) {

    public MessageRequest {
        message = Objects.requireNonNullElse(message, "");
        fileIds = Objects.requireNonNullElse(fileIds, Set.of());
    }

    @AssertTrue(message = "A mensagem precisa ter texto ou arquivo")
    public boolean isFilled() {
        return !message.isBlank() || !fileIds.isEmpty();
    }

}
