package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PncpModality(

        @JsonProperty("id") int id,
        @JsonProperty("nome") String name

) {

    public String words() {
        return PortalName.of(name).words();
    }

    public boolean isInPerson() {
        return words().endsWith("PRESENCIAL");
    }

}
