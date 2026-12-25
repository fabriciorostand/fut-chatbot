package com.chatbot.licita.evals;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EvalResultTest {

    private final EvalTurn definition = turn("O que é vistoria?", "conceitual", "vistoria prévia");
    private final EvalTurn citation = turn("O que diz o art. 63?", "citacao", "habilitação");
    private final EvalCase conversation = new EvalCase("vistoria", null, "julgamento_e_propostas", List.of(definition, citation));

    @Test
    void passesWhenEveryTurnPasses() {
        EvalResult result = resultOf("É a vistoria prévia do local.", "Trata da habilitação.");

        assertThat(result.passed()).isTrue();
    }

    @Test
    void failsWhenOneTurnFails() {
        EvalResult result = resultOf("É a vistoria prévia do local.", "Trata do julgamento.");

        assertThat(result.passed()).isFalse();
        assertThat(result.termCoverage()).isEqualTo(0.5);
    }

    @Test
    void summarizesOnlyTheMatchingTurns() {
        EvalSummary summary = new EvalSummary(List.of(resultOf("É a vistoria prévia do local.", "Trata do julgamento.")));

        assertThat(summary.passRate()).isZero();
        assertThat(summary.matchingTurns(turn -> turn.intent().equals("conceitual")).passRate()).isEqualTo(1.0);
        assertThat(summary.matchingTurns(turn -> turn.intent().equals("citacao")).passRate()).isZero();
        assertThat(summary.matchingTurns(turn -> turn.intent().equals("comparativa")).conversations()).isZero();
    }

    private EvalResult resultOf(String firstAnswer, String secondAnswer) {
        return new EvalResult(conversation, 1, List.of(answer(definition, firstAnswer), answer(citation, secondAnswer)));
    }

    private EvalAnswer answer(EvalTurn turn, String text) {
        return new EvalAnswer(turn, List.of(), List.of(), List.of(), "", text, Duration.ofSeconds(1));
    }

    private EvalTurn turn(String question, String intent, String expectedTerm) {
        EvalTurn.Flags flags = new EvalTurn.Flags(false, false, false, false);

        return new EvalTurn(question, intent, flags, List.of(), List.of(expectedTerm), List.of(), List.of());
    }

}
