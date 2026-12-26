package com.chatbot.licita.domains.biddingresult.pncp;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PeriodTest {

    @Test
    void splitsWithoutLeavingAnyDayOut() {
        Period period = new Period(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 4, 10));

        assertThat(period.splitEvery(1)).containsExactly(
                new Period(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 27)),
                new Period(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 27)),
                new Period(LocalDate.of(2026, 3, 28), LocalDate.of(2026, 4, 10))
        );
        assertThat(Period.of(2026).splitEvery(3)).hasSize(4);
    }

}
