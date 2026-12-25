package com.chatbot.licita.domains.biddingresult;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;

import java.util.List;

public record BiddingOutcome(OutcomeStatus status, List<BiddingResultEntity> results, List<PncpPurchase> options, List<String> missing) {

    public static BiddingOutcome published(List<BiddingResultEntity> results) {
        return new BiddingOutcome(OutcomeStatus.PUBLISHED, results, List.of(), List.of());
    }

    public static BiddingOutcome several(List<PncpPurchase> options) {
        return new BiddingOutcome(OutcomeStatus.SEVERAL, List.of(), options, List.of());
    }

    public static BiddingOutcome without(OutcomeStatus status) {
        return new BiddingOutcome(status, List.of(), List.of(), List.of());
    }

    public static BiddingOutcome incomplete(List<String> missing) {
        return new BiddingOutcome(OutcomeStatus.INCOMPLETE, List.of(), List.of(), missing);
    }

    public boolean isPublished() {
        return status == OutcomeStatus.PUBLISHED;
    }

    public BiddingEntity bidding() {
        return results.get(0).getBidding();
    }

}
