package com.chatbot.licita.domains.challenge;

import org.springframework.ai.document.Document;

import java.util.List;
import java.util.stream.Stream;

public record ChallengeMaterial(
        ChallengeType type,
        String points,
        List<Document> chunks,
        List<Document> provisions,
        ChallengeDeadline deadline
) {

    public List<Document> citablePages() {
        if (deadline.reference() == null) {
            return chunks;
        }

        Document deadlinePage = Document.builder()
                .text(deadline.notice())
                .metadata(deadline.reference().toMetadata())
                .build();

        return Stream.concat(chunks.stream(), Stream.of(deadlinePage))
                .toList();
    }

}
