package com.chatbot.licita.domains.bidding.similar;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.BiddingIndex;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class SimilarBiddingFinder {

    private static final int CANDIDATES = 20;

    private final BiddingIndex biddingIndex;
    private final ChatClient similarBiddingChoiceChatClient;
    private final PromptTemplate similarBiddingChoiceTemplate;

    public List<BiddingEntity> find(String wanted, List<UUID> excludedIds) {
        List<BiddingEntity> candidates = biddingIndex.closestTo(wanted, excludedIds, CANDIDATES);

        if (candidates.isEmpty()) {
            return List.of();
        }

        return choose(wanted, candidates);
    }

    private List<BiddingEntity> choose(String wanted, List<BiddingEntity> candidates) {
        SimilarBiddings similar = similarBiddingChoiceChatClient.prompt()
                .user(similarBiddingChoiceTemplate.render(Map.of("wanted", wanted, "biddings", listOf(candidates))))
                .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .call()
                .entity(SimilarBiddings.class);

        return similar.biddings()
                .stream()
                .map(SimilarBidding::number)
                .filter(number -> number > 0 && number <= candidates.size())
                .distinct()
                .map(number -> candidates.get(number - 1))
                .toList();
    }

    private String listOf(List<BiddingEntity> candidates) {
        return IntStream.range(0, candidates.size())
                .mapToObj(position -> position + 1 + ". " + candidates.get(position).getObject())
                .collect(Collectors.joining("\n"));
    }

}
