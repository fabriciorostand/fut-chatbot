package com.chatbot.licita.evals;

import java.util.ArrayList;
import java.util.List;

record SavedInconsistency(String description, String proposalEffect, int page, String excerpt, Integer otherPage, String otherExcerpt) {

    List<Integer> pages() {
        List<Integer> pages = new ArrayList<>(List.of(page));

        if (otherPage != null) {
            pages.add(otherPage);
        }

        return pages;
    }

    String text() {
        return description + " " + excerpt + " " + otherExcerpt;
    }

    String describe() {
        return description + " (p. " + pages() + ")\n  Efeito: " + proposalEffect
                + "\n  Trecho: " + excerpt
                + (otherExcerpt == null ? "" : "\n  Outro trecho: " + otherExcerpt);
    }

}
