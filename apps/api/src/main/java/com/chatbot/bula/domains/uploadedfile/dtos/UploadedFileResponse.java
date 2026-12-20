package com.chatbot.bula.domains.uploadedfile.dtos;

import com.chatbot.bula.domains.bidding.dtos.BiddingResponse;
import com.chatbot.bula.domains.uploadedfile.UploadedFileType;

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
