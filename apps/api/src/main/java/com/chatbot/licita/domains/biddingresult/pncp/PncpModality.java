package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PncpModality(

        @JsonProperty("id") int id,
        @JsonProperty("nome") String name

) {
}
