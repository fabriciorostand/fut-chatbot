package com.chatbot.licita.domains.uploadedfile.identification;

import com.chatbot.licita.domains.bidding.BiddingDetails;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;

public record IdentifiedFile(

        UploadedFileType type,
        Integer termsStartPage,
        BiddingDetails bidding

) {
}
