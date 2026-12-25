package com.chatbot.licita.evals;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public record EvalCase(

        String id,
        String variantOf,
        String category,
        List<EvalTurn> turns

) {

    public boolean isVariant() {
        return variantOf != null;
    }

    public boolean isMultiTurn() {
        return turns.size() > 1;
    }

    public List<String> questions() {
        return turns.stream()
                .map(EvalTurn::question)
                .toList();
    }

    public Map<String, List<String>> input() {
        return Map.of("questions", questions());
    }

    public Map<String, List<Map<String, List<String>>>> expectedOutput() {
        List<Map<String, List<String>>> expectedAnswers = turns.stream()
                .map(EvalTurn::expectedOutput)
                .toList();

        return Map.of("turns", expectedAnswers);
    }

    public Map<String, Object> metadata() {
        return Map.of(
                "category", category,
                "intent", intents(),
                "isRevoked", anyTurn(turn -> turn.flags().isRevoked()),
                "isAmbiguous", anyTurn(turn -> turn.flags().isAmbiguous()),
                "expectsAbstention", anyTurn(turn -> turn.flags().expectsAbstention()),
                "isColloquial", anyTurn(turn -> turn.flags().isColloquial()),
                "multiSource", anyTurn(EvalTurn::multiSource),
                "multiTurn", isMultiTurn(),
                "variantOf", isVariant() ? variantOf : ""
        );
    }

    private String intents() {
        return turns.stream()
                .map(EvalTurn::intent)
                .distinct()
                .collect(Collectors.joining(", "));
    }

    private boolean anyTurn(Predicate<EvalTurn> condition) {
        return turns.stream().anyMatch(condition);
    }

}
