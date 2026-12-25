package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PncpAgency(

        @JsonProperty("cnpj") String cnpj,
        @JsonProperty("razaoSocial") String name

) {

    public String root() {
        return cnpj.substring(0, 8);
    }

}
