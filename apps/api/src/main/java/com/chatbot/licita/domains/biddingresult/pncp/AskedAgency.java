package com.chatbot.licita.domains.biddingresult.pncp;

import java.util.Objects;

public record AskedAgency(String name, String city, String state) {

    public AskedAgency {
        city = Objects.requireNonNullElse(city, "").strip();
        state = Objects.requireNonNullElse(state, "").strip();
    }

    public boolean hasCity() {
        return !city.isEmpty();
    }

    public boolean hasState() {
        return !state.isEmpty();
    }

}
