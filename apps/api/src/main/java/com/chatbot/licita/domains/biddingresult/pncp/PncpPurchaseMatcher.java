package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.NumberParts;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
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

        return isSameBidding(matching) ? matching : List.of();
    }

    public List<PncpPurchase> withNumber(String number, int year, List<PncpPurchase> purchases) {
        Map<NumberParts, PncpPurchase> purchaseByProcess = purchases.stream()
                .filter(purchase -> purchase.year() == year)
                .filter(purchase -> numberOf(purchase.number()).equals(numberOf(number)))
                .collect(Collectors.toMap(
                        purchase -> NumberParts.of(purchase.process()),
                        Function.identity(),
                        (first, second) -> first.hasResult() ? first : second,
                        LinkedHashMap::new));

        return List.copyOf(purchaseByProcess.values());
    }

    private boolean isSameBidding(List<PncpPurchase> purchases) {
        return purchases.stream()
                .map(purchase -> List.of(NumberParts.of(purchase.number()), NumberParts.of(purchase.process())))
                .distinct()
                .count() == 1;
    }

    private NumberParts numberOf(String number) {
        String withoutYear = number.replaceFirst("/\\d{4}$", "");
        String withoutPortalPrefix = withoutYear.replaceFirst("^9(?=\\d{4}$)", "");

        return NumberParts.of(withoutPortalPrefix);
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
