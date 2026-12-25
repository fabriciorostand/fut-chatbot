package com.chatbot.licita.evals;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class EvalAnswerTest {

    private static final String ARTICLE_11 = "A alta administração é responsável pela governança das contratações.";

    private final EvalTurn governance = turn(ExpectedSource.of("Lei 14.133/2021, art. 11, parágrafo único"),
            List.of("alta administração", "governança"), List.of("planejamento estratégico"), List.of("não possui um artigo 11"));

    @Test
    void passesWithoutComplementaryTerms() {
        EvalAnswer answer = answer(governance, List.of(), ARTICLE_11, "Trata da alta administração e da governança.");

        assertThat(answer.passed()).isTrue();
        assertThat(answer.termCoverage()).isCloseTo(0.67, offset(0.01));
    }

    @Test
    void failsWithoutOneEssentialTerm() {
        EvalAnswer answer = answer(governance, List.of(), ARTICLE_11, "Trata da alta administração e do planejamento estratégico.");

        assertThat(answer.passed()).isFalse();
        assertThat(answer.failureCause()).isEqualTo(FailureCause.GENERATION);
    }

    @Test
    void failsWhenAnswerOpensWithRefusal() {
        EvalAnswer answer = answer(governance, List.of(), ARTICLE_11,
                "O trecho **não contém** o parágrafo único.\n\nEle trata da alta administração e da governança.");

        assertThat(answer.refusedUnexpectedly()).isTrue();
        assertThat(answer.passed()).isFalse();
    }

    @Test
    void acceptsCaveatAtTheEnd() {
        EvalAnswer answer = answer(governance, List.of(), ARTICLE_11,
                "Trata da alta administração.\n\nEla responde pela governança.\n\nO regulamento não foi localizado na base.");

        assertThat(answer.refusedUnexpectedly()).isFalse();
        assertThat(answer.passed()).isTrue();
    }

    @Test
    void failsWithForbiddenTerm() {
        EvalAnswer answer = answer(governance, List.of(), ARTICLE_11,
                "Alta administração e governança, mas a lei não possui um artigo 11.");

        assertThat(answer.passed()).isFalse();
    }

    @Test
    void blamesGenerationWhenUpdatedValueWasRetrieved() {
        EvalAnswer answer = answer(governance, List.of(), ARTICLE_11 + " Valor atualizado: R$ 10.478,74.",
                "Alta administração e governança, com limite de R$ 8.000,00.", new OutdatedValue("8.000,00", "10.478,74"));

        assertThat(answer.passed()).isFalse();
        assertThat(answer.failureCause()).isEqualTo(FailureCause.GENERATION);
    }

    @Test
    void blamesRetrievalWhenUpdatedValueWasNotRetrieved() {
        EvalAnswer answer = answer(governance, List.of(), ARTICLE_11,
                "Alta administração e governança, com limite de R$ 8.000,00.", new OutdatedValue("8.000,00", "10.478,74"));

        assertThat(answer.failedBy(FailureCause.RETRIEVAL)).isTrue();
    }

    @Test
    void blamesRetrievalWhenSourceIsMissing() {
        EvalAnswer answer = answer(governance, governance.expectedProvisions(), "", "Não sei.");

        assertThat(answer.failedBy(FailureCause.RETRIEVAL)).isTrue();
    }

    @Test
    void blamesRetrievalWhenEssentialTermWasNotRetrieved() {
        EvalAnswer answer = answer(governance, List.of(), "A alta administração responde.", "Trata da alta administração.");

        assertThat(answer.failedBy(FailureCause.RETRIEVAL)).isTrue();
    }

    @Test
    void scoresShareOfRetrievedClauses() {
        ExpectedSource clauses = new ExpectedSource(List.of("Lei 14.133/2021, art. 75, I", "Lei 14.133/2021, art. 75, II",
                "Lei 14.133/2021, art. 75, III", "Lei 14.133/2021, art. 75, IV"));
        EvalTurn exemptions = turn(clauses, List.of("dispensa"), List.of(), List.of());
        EvalAnswer answer = answer(exemptions, List.of("Lei 14.133/2021, art. 75, IV"), "dispensa", "São casos de dispensa.");

        assertThat(answer.sourceRecall()).isEqualTo(0.75);
        assertThat(answer.passed()).isFalse();
    }

    private EvalAnswer answer(EvalTurn turn, List<String> missingSources, String context, String text, OutdatedValue... outdatedValues) {
        return new EvalAnswer(turn, List.of(), missingSources, List.of(outdatedValues), context, text, Duration.ofSeconds(1));
    }

    private EvalTurn turn(ExpectedSource source, List<String> essentialTerms, List<String> complementaryTerms, List<String> forbiddenTerms) {
        EvalTurn.Flags flags = new EvalTurn.Flags(false, false, false, false);

        return new EvalTurn("Pergunta", "conceitual", flags, List.of(source), essentialTerms, complementaryTerms, forbiddenTerms);
    }

}
