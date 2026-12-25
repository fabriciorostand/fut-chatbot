package com.chatbot.licita.evals;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public record EvalMatrix(

        int repetitions,
        Map<String, List<String>> models,
        Map<String, Map<String, List<String>>> calls,
        Map<String, Map<String, String>> parameters,
        List<Redundancy> redundancies

) {

    public EvalMatrix {
        Set<String> unknownCalls = new TreeSet<>(calls.keySet());
        unknownCalls.removeAll(EvalConfig.callKeys());

        if (!unknownCalls.isEmpty()) {
            throw new IllegalArgumentException("Unknown calls in eval matrix: " + unknownCalls);
        }
    }

    public record Redundancy(String when, String equals, String ignore) {
    }

    public List<EvalConfig> configs() {
        List<EvalConfig> configs = new ArrayList<>();

        models.forEach((provider, names) -> {
            for (String model : names) {
                for (Map<String, CallChoice> choices : callCombinations()) {
                    for (Map<String, String> labels : combinations()) {
                        configs.add(new EvalConfig(provider, model, choices, labelsOf(choices, labels), valuesOf(labels)));
                    }
                }
            }
        });

        return configs;
    }

    private List<Map<String, CallChoice>> callCombinations() {
        List<Map<String, CallChoice>> combinations = List.of(new LinkedHashMap<>());

        for (Map.Entry<String, Map<String, List<String>>> call : calls.entrySet()) {
            combinations = expandCall(combinations, call);
        }

        return combinations;
    }

    private List<Map<String, CallChoice>> expandCall(List<Map<String, CallChoice>> combinations,
                                                     Map.Entry<String, Map<String, List<String>>> call) {
        List<Map<String, CallChoice>> expanded = new ArrayList<>();

        for (Map<String, CallChoice> combination : combinations) {
            call.getValue().forEach((provider, names) -> {
                for (String model : names) {
                    Map<String, CallChoice> next = new LinkedHashMap<>(combination);
                    next.put(call.getKey(), new CallChoice(provider, model));
                    expanded.add(next);
                }
            });
        }

        return expanded;
    }

    private Map<String, String> labelsOf(Map<String, CallChoice> choices, Map<String, String> parameterLabels) {
        Map<String, String> labels = new LinkedHashMap<>();

        choices.forEach((phase, choice) -> {
            if (variesModel(phase)) {
                labels.put(phase, choice.model());
            }
        });
        labels.putAll(parameterLabels);

        return labels;
    }

    private boolean variesModel(String phase) {
        return calls.get(phase)
                .values()
                .stream()
                .mapToInt(List::size)
                .sum() > 1;
    }

    private List<Map<String, String>> combinations() {
        List<Map<String, String>> combinations = List.of(new LinkedHashMap<>());

        for (Map.Entry<String, Map<String, String>> parameter : parameters.entrySet()) {
            combinations = expand(combinations, parameter);
        }

        return combinations.stream()
                .map(this::withoutRedundancies)
                .distinct()
                .toList();
    }

    private List<Map<String, String>> expand(List<Map<String, String>> combinations,
                                             Map.Entry<String, Map<String, String>> parameter) {
        List<Map<String, String>> expanded = new ArrayList<>();

        for (Map<String, String> combination : combinations) {
            for (String label : parameter.getValue().keySet()) {
                Map<String, String> next = new LinkedHashMap<>(combination);
                next.put(parameter.getKey(), label);
                expanded.add(next);
            }
        }

        return expanded;
    }

    private Map<String, String> withoutRedundancies(Map<String, String> combination) {
        Map<String, String> cleaned = new LinkedHashMap<>(combination);

        for (Redundancy redundancy : redundancies) {
            if (matches(redundancy, combination)) {
                cleaned.remove(redundancy.ignore());
            }
        }

        return cleaned;
    }

    private boolean matches(Redundancy redundancy, Map<String, String> combination) {
        String label = combination.get(redundancy.when());

        if (label == null) {
            return false;
        }

        return parameters.get(redundancy.when())
                .get(label)
                .equals(redundancy.equals());
    }

    private Map<String, String> valuesOf(Map<String, String> labels) {
        Map<String, String> values = new LinkedHashMap<>();

        labels.forEach((property, label) -> values.put(property, parameters.get(property).get(label)));

        return values;
    }

}
