package com.chatbot.licita.evals;

import java.util.List;

public record ExpectedSource(List<String> provisions) {

    public static ExpectedSource of(String provision) {
        return new ExpectedSource(List.of(provision));
    }

    public boolean isList() {
        return provisions.size() > 1;
    }

    public double retrievedShare(List<String> missingSources) {
        return provisions.stream()
                .mapToDouble(provision -> missingSources.contains(provision) ? 0.0 : 1.0)
                .average()
                .orElseThrow();
    }

}
