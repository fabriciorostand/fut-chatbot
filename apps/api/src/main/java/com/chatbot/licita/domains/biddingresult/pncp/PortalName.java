package com.chatbot.licita.domains.biddingresult.pncp;

import java.text.Normalizer;

public record PortalName(String text) {

    public static PortalName of(String text) {
        String withoutAccents = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase();

        return new PortalName(withoutAccents);
    }

    public PortalName withoutState() {
        return new PortalName(text.replaceFirst("\\s*[-/]\\s*[A-Z]{2}$", ""));
    }

    public String words() {
        return text.replaceAll("[^A-Z0-9]+", " ").strip();
    }

}
