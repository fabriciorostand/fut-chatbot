package com.chatbot.licita.evals;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public record EvalResult(

        EvalCase evalCase,
        int repetition,
        List<EvalAnswer> answers

) {

    public boolean passed() {
        return answers.stream().allMatch(EvalAnswer::passed);
    }

    public double sourceRecall() {
        return average(EvalAnswer::sourceRecall);
    }

    public double termCoverage() {
        return average(EvalAnswer::termCoverage);
    }

    public EvalResult answersTo(Predicate<EvalTurn> filter) {
        List<EvalAnswer> matching = answers.stream()
                .filter(answer -> filter.test(answer.turn()))
                .toList();

        return new EvalResult(evalCase, repetition, matching);
    }

    private double average(ToDoubleFunction<EvalAnswer> metric) {
        return answers.stream()
                .mapToDouble(metric)
                .average()
                .orElse(0.0);
    }

}
