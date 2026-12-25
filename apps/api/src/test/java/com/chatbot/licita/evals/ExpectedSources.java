package com.chatbot.licita.evals;

import com.chatbot.licita.rag.CitationParser;
import com.chatbot.licita.rag.LegalReferences;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;

import java.util.Arrays;
import java.util.List;

@RequiredArgsConstructor
public class ExpectedSources {

    private final LegalReferences legalReferences;
    private final CitationParser citationParser;

    public List<String> missingIn(List<Document> passages, List<String> expectedSources) {
        return expectedSources.stream()
                .filter(source -> !isRetrieved(passages, source))
                .toList();
    }

    private boolean isRetrieved(List<Document> passages, String source) {
        return Arrays.stream(source.split("\\|"))
                .anyMatch(alternative -> passages.stream().anyMatch(passage -> covers(passage, alternative)));
    }

    private boolean covers(Document passage, String source) {
        String citation = legalReferences.citation(passage);

        if (!source.equals(citation) && !source.startsWith(citation + ", ")) {
            return false;
        }

        return citationParser.parse(source)
                .stream()
                .allMatch(provision -> legalReferences.holdsProvision(passage, provision));
    }

}
