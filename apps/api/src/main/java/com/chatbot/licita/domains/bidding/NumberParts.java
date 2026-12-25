package com.chatbot.licita.domains.bidding;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public record NumberParts(List<String> parts) {

    public static NumberParts of(String text) {
        List<String> parts = Arrays.stream(Objects.requireNonNullElse(text, "").split("\\D+"))
                .map(number -> number.replaceFirst("^0+", ""))
                .filter(number -> !number.isEmpty())
                .toList();

        return new NumberParts(parts);
    }

    public boolean startsLike(NumberParts other) {
        int common = Math.min(parts.size(), other.parts.size());

        return common > 0 && parts.subList(0, common).equals(other.parts.subList(0, common));
    }

}
