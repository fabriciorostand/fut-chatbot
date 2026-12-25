package com.chatbot.licita.domains.uploadedfile.chunk;

import java.util.UUID;

public record PageChunk(

        UUID pageId,
        String content

) {
}
