package com.chatbot.licita.domains.uploadedfile.dtos;

import com.chatbot.licita.domains.bidding.dtos.BiddingResponse;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;

import java.util.List;
import java.util.UUID;

public record UploadedFileResponse(

        UUID id,
        String name,
        int pageCount,
        List<Integer> emptyPages,
        UploadedFileType type,
        BiddingResponse bidding

) {
}
