package com.chatbot.licita.evals;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public class EvalSummary {

    private final List<EvalResult> results;

    public EvalSummary(List<EvalResult> results) {
        this.results = results;
    }

    public static String percent(double value) {
        return String.format(Locale.ROOT, "%.0f%%", value * 100);
    }

    public int conversations() {
        return results.size();
    }

    public long passedConversations() {
        return results.stream()
                .filter(EvalResult::passed)
                .count();
    }

    public List<EvalAnswer> answers() {
        return results.stream()
                .flatMap(result -> result.answers().stream())
                .toList();
    }

    public long unexpectedRefusals() {
        return answers().stream()
                .filter(EvalAnswer::refusedUnexpectedly)
                .count();
    }

    public long failuresBy(FailureCause cause) {
        return answers().stream()
                .filter(answer -> answer.failedBy(cause))
                .count();
    }

    public double passRate() {
        return average(results, result -> result.passed() ? 1.0 : 0.0);
    }

    public double sourceRecall() {
        return average(results, EvalResult::sourceRecall);
    }

    public double termCoverage() {
        return average(results, EvalResult::termCoverage);
    }

    public double averageSeconds() {
        return average(answers(), answer -> answer.elapsed().toMillis() / 1000.0);
    }

    public long consistentCases() {
        return caseIds().stream()
                .filter(id -> ofCase(id).passedConversations() == ofCase(id).conversations())
                .count();
    }

    public List<String> caseIds() {
        return cases().stream()
                .map(EvalCase::id)
                .toList();
    }

    public List<EvalCase> cases() {
        return results.stream()
                .map(EvalResult::evalCase)
                .distinct()
                .toList();
    }

    public List<String> categories() {
        return cases().stream()
                .map(EvalCase::category)
                .distinct()
                .toList();
    }

    public List<String> intents() {
        return cases().stream()
                .flatMap(evalCase -> evalCase.turns().stream())
                .map(EvalTurn::intent)
                .distinct()
                .toList();
    }

    public EvalSummary matching(Predicate<EvalCase> filter) {
        List<EvalResult> matching = results.stream()
                .filter(result -> filter.test(result.evalCase()))
                .toList();

        return new EvalSummary(matching);
    }

    public EvalSummary matchingTurns(Predicate<EvalTurn> filter) {
        List<EvalResult> matching = results.stream()
                .map(result -> result.answersTo(filter))
                .filter(result -> !result.answers().isEmpty())
                .toList();

        return new EvalSummary(matching);
    }

    public EvalSummary ofCase(String id) {
        return matching(evalCase -> evalCase.id().equals(id));
    }

    public EvalSummary ofRepetition(int repetition) {
        List<EvalResult> ofRepetition = results.stream()
                .filter(result -> result.repetition() == repetition)
                .toList();

        return new EvalSummary(ofRepetition);
    }

    public List<EvalResult> results() {
        return results;
    }

    private <T> double average(List<T> items, ToDoubleFunction<T> metric) {
        return items.stream()
                .mapToDouble(metric)
                .average()
                .orElse(0.0);
    }

}
