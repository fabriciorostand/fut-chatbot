package com.chatbot.bula.domains.uploadedfile.chunk;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FileChunkRetrieverTest {

    private static final List<UUID> FILE_IDS = List.of(UUID.randomUUID());

    private final FileChunkIndex fileChunkIndex = mock(FileChunkIndex.class);
    private final FileChunkRetriever fileChunkRetriever = new FileChunkRetriever(fileChunkIndex);

    @Test
    void searchesTheSubjectInTheBiddingFiles() {
        List<Document> chunks = List.of(new Document("a", "data da sessão", Map.of()));
        when(fileChunkIndex.search("data da sessão pública", FILE_IDS, 12)).thenReturn(chunks);

        Query query = Query.builder()
                .text("data da sessão pública")
                .context(Map.of(FileChunkRetriever.FILE_IDS, FILE_IDS))
                .build();

        assertThat(fileChunkRetriever.retrieve(query)).isEqualTo(chunks);
    }

}
