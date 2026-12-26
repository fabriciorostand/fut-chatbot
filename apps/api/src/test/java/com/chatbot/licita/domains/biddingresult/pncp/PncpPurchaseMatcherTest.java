package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PncpPurchaseMatcherTest {

    private final PncpPurchaseMatcher matcher = new PncpPurchaseMatcher();

    @Test
    void keepsTheSamePurchasePublishedByTwoSystems() {
        PncpPurchase first = purchase(24, "000005", "001361/2025");
        PncpPurchase second = purchase(62, "000005", "001361/2025");

        assertThat(matching("5", "001361/2025", first, purchase(16, "000004", "000122/2026"), second)).containsExactly(first, second);
    }

    @Test
    void findsByTheProcessWhenThePublishedNumberIsAnother() {
        PncpPurchase purchase = purchase(214, "153", "00200.014979/2025-11");

        assertThat(matching("90066", "00200.014979/2025", purchase, purchase(212, "152", "00200.000032/2026-04"))).containsExactly(purchase);
    }

    @Test
    void findsByTheNumberWhenTheProcessIsNotTheSame() {
        PncpPurchase purchase = purchase(9, "11", "27667");

        assertThat(matching("11", "CIASC 2026.05", purchase, purchase(10, "16", "27734"))).containsExactly(purchase);
    }

    @Test
    void usesTheNumberToSeparatePurchasesOfTheSameProcess() {
        PncpPurchase purchase = purchase(58, "90025", "00200.020685/2025");

        assertThat(matching("90025", "00200.020685/2025-10", purchase(53, "90024", "00200.020685/2025"), purchase)).containsExactly(purchase);
    }

    @Test
    void findsNothingWhenTheNumberBelongsToDifferentPurchases() {
        assertThat(matching("90001", null, purchase(59, "90001", "35014.1/2025"), purchase(62, "90001", "35014.2/2025"))).isEmpty();
    }

    @Test
    void joinsTheSameBiddingPublishedWithTwoNumbersAndKeepsTheOneWithResult() {
        PncpPurchase withoutResult = purchase(14, "7", "282");
        PncpPurchase withResult = awarded(13, "90007", "0282");

        assertThat(matcher.withNumber("7", 2026, List.of(withoutResult, withResult))).containsExactly(withResult);
        assertThat(matcher.withNumber("90007/2026", 2026, List.of(withResult, withoutResult))).containsExactly(withResult);
    }

    @Test
    void showsEveryBiddingWithTheNumberWhenTheProcessesAreDifferent() {
        PncpPurchase health = purchase(9, "000001", "017268/2024");
        PncpPurchase education = awarded(51, "000001", "022292/2024");

        assertThat(matcher.withNumber("1", 2026, List.of(health, purchase(10, "000011", "019631/2024"), education))).containsExactly(health, education);
        assertThat(matcher.withNumber("1", 2025, List.of(health, education))).isEmpty();
    }

    private List<PncpPurchase> matching(String number, String process, PncpPurchase... purchases) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setNumber(number);
        bidding.setYear(2026);
        bidding.setProcessNumber(process);

        return matcher.matching(bidding, List.of(purchases));
    }

    private PncpPurchase purchase(int sequence, String number, String process) {
        return purchase(sequence, number, process, null);
    }

    private PncpPurchase awarded(int sequence, String number, String process) {
        return purchase(sequence, number, process, BigDecimal.TEN);
    }

    private PncpPurchase purchase(int sequence, String number, String process, BigDecimal awardedValue) {
        return new PncpPurchase("control-" + sequence, sequence, number, 2026, process, "Pregão - Eletrônico", "Mensageria",
                new PncpAgency("27834977000160", "SAAE"), new PncpUnit("SEDE", "ES"), awardedValue);
    }

}
