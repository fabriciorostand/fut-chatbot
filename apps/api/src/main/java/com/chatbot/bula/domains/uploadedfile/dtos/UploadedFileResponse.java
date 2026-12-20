package com.chatbot.bula.domains.uploadedfile.dtos;

import java.util.List;
import java.util.UUID;

public record UploadedFileResponse(

        UUID id,
        String name,
        int pageCount,
        List<Integer> emptyPages

) {
}
