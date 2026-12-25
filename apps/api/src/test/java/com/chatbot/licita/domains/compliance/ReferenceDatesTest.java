package com.chatbot.licita.domains.compliance;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class ReferenceDatesTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 21);

    private final ReferenceDates referenceDates = new ReferenceDates(Clock.fixed(MONDAY.atTime(10, 0).atZone(SAO_PAULO).toInstant(), SAO_PAULO));

    @Test
    void usesTheSessionDateWhenTheSessionIsAhead() {
        ReferenceDate date = referenceDates.of(biddingWithSessionAt(LocalDateTime.of(2027, 2, 10, 9, 0)));

        assertThat(date).isEqualTo(new ReferenceDate(LocalDate.of(2027, 2, 10),
                "A sessão será em 10/02/2027. Conferi a validade das certidões nessa data.", false));
    }

    @Test
    void warnsAboutRenewalWhenTheSessionIsUpToFiveBusinessDaysAhead() {
        assertThat(referenceDates.of(biddingWithSessionAt(LocalDateTime.of(2026, 12, 28, 9, 0))).tightForRenewal()).isTrue();
        assertThat(referenceDates.of(biddingWithSessionAt(LocalDateTime.of(2026, 12, 29, 9, 0))).tightForRenewal()).isFalse();
    }

    @Test
    void usesTodayWhenTheSessionHasPassed() {
        ReferenceDate date = referenceDates.of(biddingWithSessionAt(LocalDateTime.of(2026, 4, 9, 8, 1)));

        assertThat(date).isEqualTo(new ReferenceDate(MONDAY,
                "A sessão deste certame já ocorreu, em 09/04/2026. Conferi a validade das certidões com a data de hoje, 21/12/2026.", false));
    }

    @Test
    void usesTodayWhenTheBiddingHasNoSession() {
        ReferenceDate date = referenceDates.of(new BiddingEntity());

        assertThat(date).isEqualTo(new ReferenceDate(MONDAY,
                "O certame não informa a data da sessão. Conferi a validade das certidões com a data de hoje, 21/12/2026.", false));
        assertThat(referenceDates.of(null).date()).isEqualTo(MONDAY);
    }

    private BiddingEntity biddingWithSessionAt(LocalDateTime session) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setSessionAt(session.atZone(SAO_PAULO).toInstant());

        return bidding;
    }

}
