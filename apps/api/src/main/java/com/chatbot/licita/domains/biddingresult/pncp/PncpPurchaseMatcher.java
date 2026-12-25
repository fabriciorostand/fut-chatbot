package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.NumberParts;
import com.chatbot.licita.domains.biddingresult.AskedBidding;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
public class PncpPurchaseMatcher {

    public List<PncpPurchase> matching(BiddingEntity bidding, List<PncpPurchase> purchases) {
        List<PncpPurchase> sameProcess = purchases.stream()
                .filter(purchase -> hasProcess(purchase, bidding.getProcessNumber()))
                .toList();
        List<PncpPurchase> sameNumber = (sameProcess.isEmpty() ? purchases : sameProcess).stream()
                .filter(purchase -> hasNumber(purchase, bidding))
                .toList();
        List<PncpPurchase> matching = sameNumber.isEmpty() ? sameProcess : sameNumber;

        return separate(matching).size() == 1 ? matching : List.of();
    }

    public List<PncpPurchase> withNumberOf(AskedBidding asked, List<PncpPurchase> purchases) {
        return purchases.stream()
                .filter(purchase -> asked.year() == purchase.year())
                .filter(purchase -> NumberParts.of(asked.numberWithoutYear()).equals(NumberParts.of(purchase.number())))
                .toList();
    }

    public List<List<PncpPurchase>> separate(List<PncpPurchase> purchases) {
        Map<List<NumberParts>, List<PncpPurchase>> purchasesByBidding = purchases.stream()
                .collect(Collectors.groupingBy(
                        purchase -> List.of(NumberParts.of(purchase.number()), NumberParts.of(purchase.process())),
                        LinkedHashMap::new,
                        Collectors.toList()));

        return List.copyOf(purchasesByBidding.values());
    }

    private boolean hasProcess(PncpPurchase purchase, String process) {
        return NumberParts.of(process).startsLike(NumberParts.of(purchase.process()));
    }

    private boolean hasNumber(PncpPurchase purchase, BiddingEntity bidding) {
        return bidding.getNumber() != null
                && Objects.equals(bidding.getYear(), purchase.year())
                && NumberParts.of(bidding.getNumber()).equals(NumberParts.of(purchase.number()));
    }

}
