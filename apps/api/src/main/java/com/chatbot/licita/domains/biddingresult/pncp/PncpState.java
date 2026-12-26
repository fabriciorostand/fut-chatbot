package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PncpState(

        @JsonProperty("siglaUF") String code

) {
}
