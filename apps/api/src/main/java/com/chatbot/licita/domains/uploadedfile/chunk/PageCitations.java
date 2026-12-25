package com.chatbot.licita.domains.uploadedfile.chunk;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

@Component
public class PageCitations {

    private static final String PAGE_NUMBER = "\\d+(?!\\.?\\d)";

    private static final Pattern CITATION = Pattern.compile(
            "(?:\\b(edital|TR|arquivo),? )?\\bp(?:p|ágs?|áginas?)?\\.? (" + PAGE_NUMBER + "(?:(?:, | e )" + PAGE_NUMBER + ")*)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);

    public List<String> sourcesOf(String answer, List<Document> chunks) {
        List<MatchResult> citations = CITATION.matcher(answer)
                .results()
                .toList();

        return chunks.stream()
                .map(PageReference::of)
                .distinct()
                .filter(reference -> citations.stream().anyMatch(citation -> mentions(citation, reference)))
                .sorted(Comparator.comparing(PageReference::fileName).thenComparing(PageReference::page))
                .map(PageReference::source)
                .toList();
    }

    private boolean mentions(MatchResult citation, PageReference reference) {
        String fileLabel = citation.group(1);
        List<String> pages = List.of(citation.group(2).split(", | e "));

        return pages.contains(String.valueOf(reference.page()))
                && (fileLabel == null || fileLabel.equalsIgnoreCase(reference.fileLabel()));
    }

}
