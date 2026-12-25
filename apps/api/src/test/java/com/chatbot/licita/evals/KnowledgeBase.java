package com.chatbot.licita.evals;

import org.springframework.ai.document.Document;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

public class KnowledgeBase {

    private static final TypeReference<Map<String, Object>> METADATA = new TypeReference<>() {};

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final Map<String, Document> passages = new LinkedHashMap<>();
    private final List<Document> provisions = new ArrayList<>();

    public KnowledgeBase() throws IOException {
        for (List<String> row : rows(EvalDatabase.VECTOR_STORE)) {
            passages.put(row.get(0), new Document(row.get(1), jsonMapper.readValue(row.get(2), METADATA)));
        }

        for (List<String> row : rows(EvalDatabase.PROVISIONS)) {
            Map<String, Object> metadata = new HashMap<>(passages.get(row.get(1)).getMetadata());
            metadata.remove("atualiza");
            metadata.putAll(jsonMapper.readValue(row.get(3), METADATA));

            provisions.add(new Document(row.get(2), metadata));
        }
    }

    public List<Document> passages() {
        return passages.values()
                .stream()
                .sorted(Comparator.comparingInt(passage -> (int) passage.getMetadata().get("chunk")))
                .toList();
    }

    public List<Document> passagesAndProvisions() {
        List<Document> documents = new ArrayList<>(passages.values());
        documents.addAll(provisions);

        return documents;
    }

    private List<List<String>> rows(String seed) throws IOException {
        GZIPInputStream content = new GZIPInputStream(new ClassPathResource(seed).getInputStream());

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(content, StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(this::columns)
                    .toList();
        }
    }

    private List<String> columns(String row) {
        return Arrays.stream(row.split("\t"))
                .map(String::translateEscapes)
                .toList();
    }

}
