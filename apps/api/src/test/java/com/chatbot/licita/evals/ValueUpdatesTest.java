package com.chatbot.licita.evals;

import com.chatbot.licita.rag.CitationParser;
import com.chatbot.licita.rag.LegalReferences;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValueUpdatesTest {

    private static final Map<String, Object> CLAUSE_II = Map.of("caput", List.of("II"));

    private final CitationParser citationParser = new CitationParser();
    private final LegalReferences legalReferences = new LegalReferences(citationParser);

    private final Document article75 = passage("14.133/2021", "75", Map.of("caput", List.of("I", "II")),
            "Art. 75. É dispensável a licitação: I - valores inferiores a R$ 100.000,00; II - valores inferiores a R$ 50.000,00");
    private final Document clause75II = passage("14.133/2021", "75", CLAUSE_II, "Art. 75. II - valores inferiores a R$ 50.000,00");
    private final Document update = update("75", CLAUSE_II, "Art. 75, caput, inciso II: R$ 65.492,11 (sessenta e cinco mil reais)");

    private final ValueUpdates valueUpdates = new ValueUpdates(List.of(article75, clause75II, update), legalReferences, citationParser);

    @Test
    void findsOriginalValueOfUpdatedClause() {
        assertThat(valueUpdates.outdatedIn("O limite é de **R$ 50.000,00**.", List.of(article75)))
                .containsExactly(new OutdatedValue("50.000,00", "65.492,11"));
    }

    @Test
    void findsValueWithoutCents() {
        assertThat(valueUpdates.outdatedIn("O limite é de R$ 50.000.", List.of(article75))).hasSize(1);
    }

    @Test
    void acceptsOriginalValueWithUpdate() {
        assertThat(valueUpdates.outdatedIn("Era R$ 50.000,00 e passou a R$ 65.492,11.", List.of(article75))).isEmpty();
    }

    @Test
    void acceptsUpdateBetweenParentheses() {
        assertThat(valueUpdates.outdatedIn("O limite é de R$ 50.000,00 (atualizado para **R$ 65.492,11**).", List.of(article75))).isEmpty();
    }

    @Test
    void doesNotTakeValueForLargerOne() {
        assertThat(valueUpdates.outdatedIn("O valor é de R$ 50.000.000,00.", List.of(article75))).isEmpty();
    }

    @Test
    void acceptsSameValueFromAnotherNorm() {
        Document revokedLaw = passage("8.666/1993", "23", Map.of("caput", List.of("I")), "Art. 23. I - convite - até R$ 50.000,00");

        assertThat(valueUpdates.outdatedIn("Na Lei 8.666, o limite era de R$ 50.000,00.", List.of(revokedLaw))).isEmpty();
    }

    @Test
    void findsValueRepeatedByNormThatCitesUpdatedClause() {
        Document instruction = passage("67/2021", "4", Map.of(),
                "Art. 4º O limite é de R$ 50.000,00, de que trata o inciso II do caput do art. 75 da Lei nº 14.133, de 2021.");

        assertThat(valueUpdates.outdatedIn("O limite é de R$ 50.000,00.", List.of(instruction))).hasSize(1);
    }

    @Test
    void findsUpdateOfClause() {
        assertThat(valueUpdates.of("Lei 14.133/2021, art. 75, II"))
                .extracting(ValueUpdate::updatedTerm)
                .containsExactly("65.492,11|sessenta e cinco mil reais");
    }

    @Test
    void ignoresClauseWithoutUpdateAndWholeArticle() {
        assertThat(valueUpdates.of("Lei 14.133/2021, art. 75, III")).isEmpty();
        assertThat(valueUpdates.of("Lei 14.133/2021, art. 75")).isEmpty();
    }

    @Test
    void failsWhenUpdatedClauseHasNoOriginalValue() {
        assertThatThrownBy(() -> new ValueUpdates(List.of(update), legalReferences, citationParser))
                .isInstanceOf(IllegalStateException.class);
    }

    private Document passage(String documentName, String article, Map<String, Object> clauses, String text) {
        return new Document(text, Map.of(
                "documento", documentName,
                "artigo", article,
                "status", "Vigente",
                "paragrafo", List.of(),
                "inciso", clauses,
                "alinea", Map.of(),
                "item", Map.of()
        ));
    }

    private Document update(String article, Map<String, Object> clauses, String text) {
        return new Document(text, Map.of(
                "documento", "12.807/2025",
                "artigo", "",
                "status", "Vigente",
                "atualiza", Map.of(
                        "documento", "14.133/2021",
                        "artigo", article,
                        "paragrafo", List.of(),
                        "inciso", clauses,
                        "alinea", Map.of(),
                        "item", Map.of()
                )
        ));
    }

}
