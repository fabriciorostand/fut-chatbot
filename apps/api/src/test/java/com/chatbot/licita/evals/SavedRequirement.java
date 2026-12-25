package com.chatbot.licita.evals;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

record SavedRequirement(

        String category,
        String description,
        int page,
        String fileLabel

) {

    static boolean mentionsAny(String text, List<String> keywords) {
        String normalized = normalize(text);

        return keywords.stream()
                .map(keyword -> Pattern.compile("\\b" + Pattern.quote(normalize(keyword))))
                .anyMatch(keyword -> keyword.matcher(normalized).find());
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase();
    }

}
