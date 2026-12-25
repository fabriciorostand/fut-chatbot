package com.chatbot.licita.domains.costsheet;

import com.chatbot.licita.domains.bidding.BiddingDetails;

public record CostSheetFile(BiddingDetails bidding, CostSheetEntity costSheet) {
}
