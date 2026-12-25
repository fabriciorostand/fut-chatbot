package com.chatbot.licita.domains.uploadedfile;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SignatureDateTest {

    private final SignatureDate signatureDate = new SignatureDate();

    @Test
    void readsTheDateWrittenBelowTheSignature() {
        assertThat(signatureDate.latestIn(List.of("Edital", "Linhares-ES, 20 de março de 2026.\nPregoeiro")))
                .contains(LocalDate.of(2026, 3, 20));
    }

    @Test
    void readsNumericDateAndMonthWithoutAccent() {
        assertThat(signatureDate.latestIn(List.of("Vitória/ES, 05/04/2026")))
                .contains(LocalDate.of(2026, 4, 5));
        assertThat(signatureDate.latestIn(List.of("Linhares-ES, 1º de marco de 2026.")))
                .contains(LocalDate.of(2026, 3, 1));
    }

    @Test
    void keepsTheLatestDateOfTheDocument() {
        List<String> pages = List.of(
                "Linhares-ES, 10 de janeiro de 2026.",
                "Linhares-ES, 02 de abril de 2026.",
                "Linhares-ES, 20 de março de 2026."
        );

        assertThat(signatureDate.latestIn(pages)).contains(LocalDate.of(2026, 4, 2));
    }

    @Test
    void ignoresDatesInsideSentencesAndBlankOrInvalidDates() {
        List<String> pages = List.of(
                "designada pela Portaria nº 326/2025, de 09 de setembro de 2025, com sede à",
                "Linhares-ES, ____ de ____________ de 2026.",
                "Linhares-ES, 31 de fevereiro de 2026."
        );

        assertThat(signatureDate.latestIn(pages)).isEmpty();
    }

}
