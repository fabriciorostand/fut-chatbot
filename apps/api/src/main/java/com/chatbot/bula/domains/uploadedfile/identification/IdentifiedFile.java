package com.chatbot.bula.domains.uploadedfile.identification;

import com.chatbot.bula.domains.bidding.BiddingDetails;
import com.chatbot.bula.domains.uploadedfile.UploadedFileType;

public record IdentifiedFile(

        UploadedFileType type,
        Integer termsStartPage,
        BiddingDetails bidding

) {
}
