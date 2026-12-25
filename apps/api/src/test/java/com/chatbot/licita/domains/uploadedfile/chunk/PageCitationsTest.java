package com.chatbot.licita.domains.uploadedfile.chunk;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageCitationsTest {

    private final PageCitations pageCitations = new PageCitations();

    private final List<Document> chunks = List.of(
            chunk("edital.pdf", "NOTICE", 61),
            chunk("edital.pdf", "NOTICE", 35),
            chunk("edital.pdf", "NOTICE", 35),
            chunk("edital.pdf", "NOTICE", 18),
            chunk("termo.pdf", "TERMS_OF_REFERENCE", 35)
    );

    @Test
    void listsOnlyCitedPagesInOrder() {
        assertThat(pageCitations.sourcesOf("Exige 3% (edital, p. 61). Não exige (Edital, p. 35).", chunks))
                .containsExactly("edital.pdf, p. 35", "edital.pdf, p. 61");
    }

    @Test
    void separatesFilesWithTheSamePage() {
        assertThat(pageCitations.sourcesOf("São 60 ramais (TR, p. 35).", chunks)).containsExactly("termo.pdf, p. 35");
    }

    @Test
    void understandsSeveralPagesInOneCitation() {
        assertThat(pageCitations.sourcesOf("Está nas páginas 18 e 61.", chunks))
                .containsExactly("edital.pdf, p. 18", "edital.pdf, p. 61");
    }

    @Test
    void ignoresPagesThatWereNotRetrieved() {
        assertThat(pageCitations.sourcesOf("Está na página 99.", chunks)).isEmpty();
    }

    @Test
    void doesNotMistakeItemNumberForPage() {
        assertThat(pageCitations.sourcesOf("Garantia em dinheiro (edital, p. 18.9).", chunks)).isEmpty();
    }

    private Document chunk(String fileName, String fileType, int page) {
        return new Document("texto", PageReference.of(fileName, fileType, page).toMetadata());
    }

}
