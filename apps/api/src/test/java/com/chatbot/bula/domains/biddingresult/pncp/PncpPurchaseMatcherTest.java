package com.chatbot.bula.domains.biddingresult.pncp;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import com.chatbot.bula.domains.biddingresult.AskedBidding;
import org.junit.jupiter.api.Test;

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
    void separatesTheBiddingsWithTheAskedNumber() {
        PncpPurchase first = purchase(59, "90001", "35014.1/2025");
        PncpPurchase republished = purchase(60, "90001", "35014.1/2025");
        PncpPurchase second = purchase(62, "90001", "35014.2/2025");
        AskedBidding asked = new AskedBidding(List.of("INSS"), "INSS", "Pregão", "90001/2026", "", "Quem ganhou?");

        List<PncpPurchase> found = matcher.withNumberOf(asked, List.of(first, purchase(61, "90002", "35014.3/2025"), republished, second));

        assertThat(matcher.separate(found)).containsExactly(List.of(first, republished), List.of(second));
    }

    private List<PncpPurchase> matching(String number, String process, PncpPurchase... purchases) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setNumber(number);
        bidding.setYear(2026);
        bidding.setProcessNumber(process);

        return matcher.matching(bidding, List.of(purchases));
    }

    private PncpPurchase purchase(int sequence, String number, String process) {
        return new PncpPurchase("control-" + sequence, sequence, number, 2026, process, "Pregão - Eletrônico", "Mensageria",
                new PncpAgency("27834977000160", "SAAE"), new PncpUnit("SEDE", "ES"));
    }

}
