package com.chatbot.licita.domains.biddingresult;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;

import java.util.List;

public record BiddingOutcome(OutcomeStatus status, List<BiddingResultEntity> results, List<PncpPurchase> purchases) {

    public static BiddingOutcome published(List<BiddingResultEntity> results) {
        return new BiddingOutcome(OutcomeStatus.PUBLISHED, results, List.of());
    }

    public static BiddingOutcome withoutWinner(List<PncpPurchase> purchases) {
        return new BiddingOutcome(OutcomeStatus.WITHOUT_WINNER, List.of(), purchases);
    }

    public static BiddingOutcome without(OutcomeStatus status) {
        return new BiddingOutcome(status, List.of(), List.of());
    }

    public boolean isPublished() {
        return status == OutcomeStatus.PUBLISHED;
    }

    public BiddingEntity bidding() {
        return results.get(0).getBidding();
    }

}
