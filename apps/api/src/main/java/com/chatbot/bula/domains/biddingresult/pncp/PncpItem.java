package com.chatbot.bula.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PncpItem(

        @JsonProperty("numeroItem") int number,
        @JsonProperty("descricao") String description,
        @JsonProperty("temResultado") boolean hasResult

) {
}
