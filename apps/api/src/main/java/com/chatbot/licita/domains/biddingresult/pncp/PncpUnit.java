package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PncpUnit(

        @JsonProperty("nomeUnidade") String name,
        @JsonProperty("ufSigla") String state

) {
}
