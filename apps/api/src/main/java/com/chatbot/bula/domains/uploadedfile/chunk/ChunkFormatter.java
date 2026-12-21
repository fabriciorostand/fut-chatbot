package com.chatbot.bula.domains.uploadedfile.chunk;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ChunkFormatter implements Function<List<Document>, String> {

    @Override
    public String apply(List<Document> chunks) {
        return chunks.stream()
                .map(this::format)
                .collect(Collectors.joining("\n\n"));
    }

    private String format(Document chunk) {
        PageReference reference = PageReference.of(chunk);

        return "[" + reference.fileLabel() + ", p. " + reference.page() + "]\n" + chunk.getText();
    }

}
