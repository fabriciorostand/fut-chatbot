package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PncpCity(

        @JsonProperty("nome") String name,
        @JsonProperty("uf") PncpState state

) {

    public boolean isIn(String stateCode) {
        return state.code().equalsIgnoreCase(stateCode);
    }

    public String label() {
        return name + "/" + state.code();
    }

}
