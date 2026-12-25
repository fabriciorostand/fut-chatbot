package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record PncpPurchasePage(

        @JsonProperty("data") List<PncpPurchase> purchases,
        @JsonProperty("paginasRestantes") int remainingPages

) {
}
