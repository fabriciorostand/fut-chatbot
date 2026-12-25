package com.chatbot.licita.evals;

public record OutdatedValue(String original, String updated) {

    @Override
    public String toString() {
        return "R$ " + original + " (atual: R$ " + updated + ")";
    }

}
