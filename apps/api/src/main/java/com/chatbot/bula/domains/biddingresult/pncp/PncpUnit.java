package com.chatbot.bula.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PncpUnit(

        @JsonProperty("nomeUnidade") String name,
        @JsonProperty("ufSigla") String state

) {
}
