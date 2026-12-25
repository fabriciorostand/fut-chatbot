package com.chatbot.licita.evals;

import com.chatbot.licita.rag.CitationParser;
import com.chatbot.licita.rag.LegalCitation;
import com.chatbot.licita.rag.LegalReferences;
import org.springframework.ai.document.Document;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ValueUpdates {

    private static final String AMOUNT = "R\\$[\\s\\u00A0]*(?<value>\\d{1,3}(?:\\.\\d{3})*(?:,\\d{2})?)";
    private static final Pattern VALUE = Pattern.compile(AMOUNT);
    private static final Pattern VALUE_IN_WORDS = Pattern.compile(AMOUNT + "(?:\\s*\\((?<words>[^)]+)\\))?");

    private final LegalReferences legalReferences;
    private final CitationParser citationParser;
    private final List<ValueUpdate> updates;

    public ValueUpdates(List<Document> knowledgeBase, LegalReferences legalReferences, CitationParser citationParser) {
        this.legalReferences = legalReferences;
        this.citationParser = citationParser;
        this.updates = knowledgeBase.stream()
                .filter(legalReferences::updatesValue)
                .filter(document -> legalReferences.status(document).equals("Vigente"))
                .map(document -> updateOf(document, knowledgeBase))
                .toList();
    }

    public List<ValueUpdate> of(String provision) {
        if (citesWholeArticle(provision)) {
            return List.of();
        }

        Document citation = new Document(provision, Map.of("documento", provision));

        return updates.stream()
                .filter(update -> legalReferences.citesProvisionUpdatedBy(citation, update.document()))
                .toList();
    }

    public List<OutdatedValue> outdatedIn(String answer, List<Document> passages) {
        String plainAnswer = answer.replaceAll("[*_`]", "");

        return updates.stream()
                .filter(update -> mentions(plainAnswer, update.original()))
                .filter(update -> !mentions(plainAnswer, update.updated()))
                .filter(update -> !belongsToAnotherNorm(update, passages))
                .map(update -> new OutdatedValue(update.original(), update.updated()))
                .distinct()
                .toList();
    }

    private boolean citesWholeArticle(String provision) {
        return citationParser.parse(provision)
                .stream()
                .anyMatch(LegalCitation::citesWholeArticle);
    }

    private ValueUpdate updateOf(Document document, List<Document> knowledgeBase) {
        Document original = knowledgeBase.stream()
                .filter(candidate -> legalReferences.isUpdatedBy(candidate, document))
                .filter(candidate -> VALUE.matcher(candidate.getText()).find())
                .min(Comparator.comparingInt(candidate -> candidate.getText().length()))
                .orElseThrow(() -> new IllegalStateException("Sem valor original para: " + document.getText()));

        Matcher updated = firstValue(document);

        return new ValueUpdate(document, firstValue(original).group("value"), updated.group("value"), updated.group("words"));
    }

    private Matcher firstValue(Document document) {
        Matcher value = VALUE_IN_WORDS.matcher(document.getText());

        if (!value.find()) {
            throw new IllegalStateException("Sem valor em: " + document.getText());
        }

        return value;
    }

    private boolean belongsToAnotherNorm(ValueUpdate update, List<Document> passages) {
        return passages.stream()
                .filter(passage -> mentions(passage.getText(), update.original()))
                .anyMatch(passage -> !refersToUpdated(passage, update));
    }

    private boolean refersToUpdated(Document passage, ValueUpdate update) {
        return updates.stream()
                .filter(other -> other.original().equals(update.original()))
                .anyMatch(other -> legalReferences.isUpdatedBy(passage, other.document())
                        || legalReferences.citesProvisionUpdatedBy(passage, other.document()));
    }

    private boolean mentions(String text, String value) {
        return VALUE.matcher(text)
                .results()
                .anyMatch(result -> withoutZeroCents(result.group(1)).equals(withoutZeroCents(value)));
    }

    private String withoutZeroCents(String value) {
        return value.replaceFirst(",00$", "");
    }

}
