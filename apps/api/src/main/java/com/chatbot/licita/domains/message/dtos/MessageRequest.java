package com.chatbot.licita.domains.message.dtos;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record MessageRequest(

        @Size(max = MAX_CHARACTERS, message = "A mensagem passou do limite de caracteres")
        String message,
        Set<UUID> fileIds

) {

    private static final int MAX_CHARACTERS = 8000;

    public MessageRequest {
        message = Objects.requireNonNullElse(message, "");
        fileIds = Objects.requireNonNullElse(fileIds, Set.of());
    }

    @AssertTrue(message = "A mensagem precisa ter texto ou arquivo")
    public boolean isFilled() {
        return !message.isBlank() || !fileIds.isEmpty();
    }

}
