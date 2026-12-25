package com.chatbot.licita.evals;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class EvalDatasetTest {

    private static List<EvalCase> cases;

    @BeforeAll
    static void loadCases() throws IOException {
        cases = new EvalDataset(new KnowledgeBase()).cases();
    }

    @Test
    void variantsExpectSameAsOriginal() {
        Map<String, EvalCase> byId = cases.stream()
                .collect(Collectors.toMap(EvalCase::id, Function.identity()));

        List<EvalCase> variants = cases.stream()
                .filter(EvalCase::isVariant)
                .toList();

        assertThat(variants).isNotEmpty();
        assertThat(variants).allSatisfy(variant -> {
            EvalCase original = byId.get(variant.variantOf());

            assertThat(original).isNotNull();
            assertThat(variant.turns()).extracting(EvalTurn::expectedSources)
                    .isEqualTo(original.turns().stream().map(EvalTurn::expectedSources).toList());
            assertThat(variant.turns()).extracting(EvalTurn::essentialTerms)
                    .isEqualTo(original.turns().stream().map(EvalTurn::essentialTerms).toList());
            assertThat(variant.turns()).extracting(EvalTurn::complementaryTerms)
                    .isEqualTo(original.turns().stream().map(EvalTurn::complementaryTerms).toList());
            assertThat(variant.turns()).extracting(EvalTurn::forbiddenTerms)
                    .isEqualTo(original.turns().stream().map(EvalTurn::forbiddenTerms).toList());
        });
    }

    @Test
    void variantsAreColloquial() {
        assertThat(turnOf("limite-compras-dispensa-coloquial").flags().isColloquial()).isTrue();
        assertThat(turnOf("limite-compras-dispensa").flags().isColloquial()).isFalse();
    }

    @Test
    void turnsOverRevokedNormsAreRevoked() {
        assertThat(turnOf("modalidades-8666").flags().isRevoked()).isTrue();
        assertThat(turnOf("modalidades-14133").flags().isRevoked()).isFalse();
    }

    @Test
    void listsEveryClauseOfArticle() {
        assertThat(turnOf("dispensa-14133").expectedProvisions())
                .hasSize(18)
                .startsWith("Lei 14.133/2021, art. 75, I")
                .endsWith("Lei 14.133/2021, art. 75, XVIII");
    }

    @Test
    void requiresCurrentValueAndDecreeOfUpdatedClause() {
        EvalTurn turn = turnOf("limite-compras-dispensa");

        assertThat(turn.essentialTerms()).anyMatch(term -> term.startsWith("65.492,11|"));
        assertThat(turn.expectedProvisions()).contains("Decreto 12.807/2025, Anexo único");
    }

    @Test
    void everyCaseHasTurns() {
        assertThat(cases).allSatisfy(evalCase -> assertThat(evalCase.turns()).isNotEmpty());
    }

    @Test
    void answerableTurnsHaveEssentialTerms() {
        assertThat(cases).allSatisfy(evalCase ->
                assertThat(evalCase.turns()).allSatisfy(turn ->
                        assertThat(turn.essentialTerms().isEmpty()).isEqualTo(turn.flags().expectsAbstention())));
    }

    @Test
    void essentialTermsAreNotOnlyNumbers() {
        assertThat(cases).allSatisfy(evalCase ->
                assertThat(evalCase.turns()).allSatisfy(turn ->
                        assertThat(turn.essentialTerms()).noneMatch(term -> term.matches("\\d+"))));
    }

    private EvalTurn turnOf(String id) {
        return cases.stream()
                .filter(evalCase -> evalCase.id().equals(id))
                .findFirst()
                .orElseThrow()
                .turns()
                .get(0);
    }

}
