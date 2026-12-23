package com.chatbot.bula.domains.biddingresult;

import com.chatbot.bula.domains.biddingresult.pncp.PncpControlNumber;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AskedBiddingTest {

    @Test
    void separatesTheNumberFromTheYear() {
        AskedBidding asked = new AskedBidding(List.of("INSS"), "INSS", "Pregão", "00012/2025", "", "Quem ganhou?");

        assertThat(asked.numberWithoutYear()).isEqualTo("12");
        assertThat(asked.year()).isEqualTo(2025);
        assertThat(asked.missing()).isEmpty();
    }

    @Test
    void tellsWhatIsMissing() {
        assertThat(new AskedBidding(List.of("INSS"), "INSS", "Pregão", "90001", "", "Quem ganhou?").missing()).containsExactly("o número e o ano");
        assertThat(new AskedBidding(List.of("INSS"), "INSS", "", "90001/2025", "", "Quem ganhou?").missing()).containsExactly("a modalidade");
        assertThat(new AskedBidding(Arrays.asList("", null), null, "Pregão", "90001/2025", null, null).missing()).containsExactly("o órgão");
    }

    @Test
    void readsTheControlNumber() {
        AskedBidding asked = new AskedBidding(null, null, null, null, "PNCP 27834977000160-1-000024/2026", "Quem ganhou?");

        assertThat(asked.controlNumber()).contains(new PncpControlNumber("27834977000160", 2026, 24));
        assertThat(asked.controlNumber().orElseThrow().text()).isEqualTo("27834977000160-1-000024/2026");
    }

}
