package com.chatbot.licita.evals;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SavedRequirementTest {

    private final ExpectedRequirement fgts = new ExpectedRequirement("fgts", "TAX_AND_LABOR", List.of(11, 40), List.of("fgts", "fundo de garantia"), "");

    @Test
    void matchesKeywordsIgnoringAccentsAndCase() {
        SavedRequirement saved = new SavedRequirement("TAX_AND_LABOR", "Prova de regularidade com o Fundo de Garantia", 11, "edital");

        assertThat(fgts.describes(saved)).isTrue();
        assertThat(fgts.citesTheRightPage(saved)).isTrue();
    }

    @Test
    void needsTheSameCategoryAndTheStartOfAWord() {
        SavedRequirement otherCategory = new SavedRequirement("DECLARATIONS", "Regularidade com o FGTS", 11, "edital");
        SavedRequirement insideAWord = new SavedRequirement("TAX_AND_LABOR", "Certidão XFGTS", 12, "edital");

        assertThat(fgts.describes(otherCategory)).isFalse();
        assertThat(fgts.describes(insideAWord)).isFalse();
        assertThat(SavedRequirement.mentionsAny("Atestado com integração por API", List.of("api"))).isTrue();
        assertThat(SavedRequirement.mentionsAny("Capital social mínimo", List.of("api"))).isFalse();
    }

}
