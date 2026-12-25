package com.chatbot.licita.domains.bidding;

import com.chatbot.licita.domains.uploadedfile.identification.ExtractedBidding;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class BiddingDetailsTest {

    @Test
    void convertsExtractedText() {
        BiddingDetails details = BiddingDetails.of(new ExtractedBidding(
                " SAAE de Linhares ", "27.834.977/0001-65", "Pregão Eletrônico", "05/2026", "2026",
                "001361/2025", "Plataforma multicanal", "2026-04-09T09:00"), "72571.00");

        assertThat(details).isEqualTo(new BiddingDetails(
                "SAAE de Linhares", "27834977000165", "Pregão Eletrônico", "5", 2026,
                "001361/2025", "Plataforma multicanal", new BigDecimal("72571.00"), Instant.parse("2026-04-09T12:00:00Z")));
    }

    @ParameterizedTest
    @CsvSource({"1480000.00, 1480000.00", "'1.480.000,00', 1480000.00", "24000, 24000"})
    void readsMoneyInBothFormats(String value, BigDecimal expected) {
        assertThat(BiddingDetails.of(empty(), value).estimatedValue()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "sigiloso", "2026-02-31T09:00", "09/04/2026"})
    void leavesUnreadableDataEmpty(String value) {
        BiddingDetails details = BiddingDetails.of(new ExtractedBidding("", value, "", "", value, "", "", value), value);

        assertThat(details).hasAllNullFieldsOrProperties();
    }

    @Test
    void needsAgencyAndNumberOrProcess() {
        assertThat(identifies("SAAE", "5", "2026", "")).isTrue();
        assertThat(identifies("SAAE", "", "", "1361/2025")).isTrue();
        assertThat(identifies("SAAE", "5", "", "")).isFalse();
        assertThat(identifies("", "5", "2026", "1361/2025")).isFalse();
    }

    private boolean identifies(String agencyName, String number, String year, String processNumber) {
        return BiddingDetails.of(new ExtractedBidding(agencyName, "", "", number, year, processNumber, "", ""), "")
                .identifiesBidding();
    }

    private ExtractedBidding empty() {
        return new ExtractedBidding("", "", "", "", "", "", "", "");
    }

}
