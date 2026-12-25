package com.chatbot.licita.evals;

import com.chatbot.licita.rag.CitationParser;
import com.chatbot.licita.rag.LegalReferences;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

public class SourceCatalog {

    private static final String EVERY_CLAUSE = ", todos os incisos";
    private static final String EVERY_PARAGRAPH = ", todos os parágrafos";

    private final List<Document> passages;
    private final LegalReferences legalReferences;
    private final CitationParser citationParser;
    private final ExpectedSources expectedSources;

    public SourceCatalog(List<Document> passages, LegalReferences legalReferences, CitationParser citationParser) {
        this.passages = passages;
        this.legalReferences = legalReferences;
        this.citationParser = citationParser;
        this.expectedSources = new ExpectedSources(legalReferences, citationParser);
    }

    public ExpectedSource resolve(String source) {
        if (source.endsWith(EVERY_CLAUSE)) {
            String parent = source.replace(EVERY_CLAUSE, "");

            return everyProvision(parent, passage -> clauses(passage, parent));
        }

        if (source.endsWith(EVERY_PARAGRAPH)) {
            return everyProvision(source.replace(EVERY_PARAGRAPH, ""), this::paragraphs);
        }

        return ExpectedSource.of(source);
    }

    public boolean isRevoked(ExpectedSource source) {
        return source.provisions()
                .stream()
                .flatMap(this::passagesOf)
                .anyMatch(passage -> legalReferences.status(passage).equals("Revogada"));
    }

    private ExpectedSource everyProvision(String parent, Function<Document, List<String>> provisionsOf) {
        List<String> provisions = passagesOf(parent)
                .flatMap(passage -> provisionsOf.apply(passage).stream())
                .distinct()
                .map(provision -> parent + ", " + provision)
                .toList();

        if (provisions.isEmpty()) {
            throw new IllegalStateException("Nenhum dispositivo na base para: " + parent);
        }

        return new ExpectedSource(provisions);
    }

    private Stream<Document> passagesOf(String source) {
        return passages.stream()
                .filter(passage -> expectedSources.missingIn(List.of(passage), List.of(source)).isEmpty());
    }

    @SuppressWarnings("unchecked")
    private List<String> clauses(Document passage, String parent) {
        Map<String, List<String>> clauses = (Map<String, List<String>>) passage.getMetadata().get("inciso");
        String paragraph = citationParser.parse(parent)
                .get(0)
                .paragraph();

        return clauses.getOrDefault(paragraph == null ? "caput" : paragraph, List.of());
    }

    @SuppressWarnings("unchecked")
    private List<String> paragraphs(Document passage) {
        return (List<String>) passage.getMetadata().get("paragrafo");
    }

}
