package com.chatbot.licita.domains.bidding.dtos;

import java.util.UUID;

public record BiddingResponse(

        UUID id,
        String agencyName,
        String number,
        Integer year

) {
}
