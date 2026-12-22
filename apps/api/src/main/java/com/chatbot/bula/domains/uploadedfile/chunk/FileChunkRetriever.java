package com.chatbot.bula.domains.uploadedfile.chunk;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FileChunkRetriever implements DocumentRetriever {

    public static final String FILE_IDS = "fileIds";

    private static final int CHUNKS_IN_ANSWER = 12;

    private final FileChunkIndex fileChunkIndex;

    @Override
    @SuppressWarnings("unchecked")
    public List<Document> retrieve(Query query) {
        List<UUID> fileIds = (List<UUID>) query.context().get(FILE_IDS);

        return fileChunkIndex.search(query.text(), fileIds, CHUNKS_IN_ANSWER);
    }

}
