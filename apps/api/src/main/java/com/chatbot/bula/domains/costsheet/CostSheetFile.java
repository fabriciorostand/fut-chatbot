package com.chatbot.bula.domains.costsheet;

import com.chatbot.bula.domains.bidding.BiddingDetails;

public record CostSheetFile(BiddingDetails bidding, CostSheetEntity costSheet) {
}
