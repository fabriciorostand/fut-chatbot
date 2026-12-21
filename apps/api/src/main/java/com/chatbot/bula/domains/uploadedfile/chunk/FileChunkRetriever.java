package com.chatbot.bula.domains.uploadedfile.chunk;

import com.chatbot.bula.rag.OriginalQuestion;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class FileChunkRetriever implements DocumentRetriever {

    public static final String FILE_IDS = "fileIds";

    private static final int CHUNKS_PER_SEARCH = 30;

    private static final int CHUNKS_IN_ANSWER = 12;

    private static final int RRF_K = 60;

    private final FileChunkIndex fileChunkIndex;

    @Override
    @SuppressWarnings("unchecked")
    public List<Document> retrieve(Query query) {
        List<UUID> fileIds = (List<UUID>) query.context().get(FILE_IDS);
        String question = (String) query.context().get(OriginalQuestion.CONTEXT_KEY);
        Map<Document, Double> scores = new LinkedHashMap<>();

        Stream.of(question, query.text())
                .distinct()
                .map(search -> fileChunkIndex.search(search, fileIds, CHUNKS_PER_SEARCH))
                .forEach(chunks -> addScores(scores, chunks));

        return scores.entrySet()
                .stream()
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .limit(CHUNKS_IN_ANSWER)
                .map(Map.Entry::getKey)
                .toList();
    }

    private void addScores(Map<Document, Double> scores, List<Document> chunks) {
        for (int position = 0; position < chunks.size(); position++) {
            scores.merge(chunks.get(position), 1.0 / (RRF_K + position + 1), Double::sum);
        }
    }

}
