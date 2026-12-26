package com.chatbot.licita.domains.biddingresult.pncp;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public record PortalName(String text) {

    private static final Set<String> CONNECTIVES = Set.of("DE", "DA", "DO", "DAS", "DOS", "E");

    public static PortalName of(String text) {
        String withoutAccentsOrOrdinals = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("[\\p{M}ªº]", "")
                .toUpperCase();

        return new PortalName(withoutAccentsOrOrdinals);
    }

    public PortalName withoutState() {
        return new PortalName(text.replaceFirst("\\s*[-/]\\s*[A-Z]{2}$", ""));
    }

    public String words() {
        return text.replaceAll("[^A-Z0-9]+", " ").strip();
    }

    public Set<String> mainWords() {
        return Arrays.stream(words().split(" "))
                .filter(word -> !CONNECTIVES.contains(word))
                .collect(Collectors.toSet());
    }

}
