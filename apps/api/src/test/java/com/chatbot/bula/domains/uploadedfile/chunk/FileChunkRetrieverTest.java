package com.chatbot.bula.domains.uploadedfile.chunk;

import com.chatbot.bula.rag.OriginalQuestion;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FileChunkRetrieverTest {

    private static final List<UUID> FILE_IDS = List.of(UUID.randomUUID());

    private final FileChunkIndex fileChunkIndex = mock(FileChunkIndex.class);
    private final FileChunkRetriever fileChunkRetriever = new FileChunkRetriever(fileChunkIndex);

    @Test
    void putsFirstTheChunkFoundByBothSearches() {
        find("precisa de visita?", "a", "b");
        find("visita técnica", "c", "b");

        assertThat(retrieve("precisa de visita?", "visita técnica")).containsExactly("b", "a", "c");
    }

    @Test
    void limitsTheChunksInTheAnswer() {
        find("multas", IntStream.range(0, 30).mapToObj(String::valueOf).toArray(String[]::new));

        assertThat(retrieve("multas", "multas")).hasSize(12).startsWith("0", "1");
    }

    private void find(String search, String... chunks) {
        List<Document> documents = Arrays.stream(chunks)
                .map(chunk -> new Document(chunk, chunk, Map.of()))
                .toList();

        when(fileChunkIndex.search(eq(search), eq(FILE_IDS), anyInt())).thenReturn(documents);
    }

    private List<String> retrieve(String question, String subject) {
        Query query = Query.builder()
                .text(subject)
                .context(Map.of(FileChunkRetriever.FILE_IDS, FILE_IDS, OriginalQuestion.CONTEXT_KEY, question))
                .build();

        return fileChunkRetriever.retrieve(query)
                .stream()
                .map(Document::getText)
                .toList();
    }

}
