package com.chatbot.bula.domains.message.bidding;

import java.util.List;

public record MentionedBiddings(

        List<BiddingLetter> cited,
        boolean all

) {

    public MentionedBiddings {
        cited = cited == null ? List.of() : cited;
    }

}
