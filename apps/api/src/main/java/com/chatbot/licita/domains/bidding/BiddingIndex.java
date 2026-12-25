package com.chatbot.licita.domains.bidding;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BiddingIndex {

    private final EmbeddingModel embeddingModel;
    private final BiddingRepository biddingRepository;

    public void add(BiddingEntity bidding) {
        if (bidding.getObject() != null) {
            biddingRepository.saveObjectEmbedding(bidding.getId(), embeddingOf(bidding.getObject()));
        }
    }

    public List<BiddingEntity> closestTo(String text, List<UUID> excludedIds, int limit) {
        return biddingRepository.findClosest(embeddingOf(text), excludedIds.toArray(UUID[]::new), limit);
    }

    private String embeddingOf(String text) {
        return Arrays.toString(embeddingModel.embed(text));
    }

}
