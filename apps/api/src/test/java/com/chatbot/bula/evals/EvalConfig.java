package com.chatbot.bula.evals;

import com.chatbot.bula.configs.langfuse.LlmCall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public record EvalConfig(

        String provider,
        String model,
        Map<String, CallChoice> calls,
        Map<String, String> labels,
        Map<String, String> properties

) {

    private static final String ANSWER = "answer";
    private static final String READING = "reading";
    private static final Set<LlmCall> ANSWER_CALLS = EnumSet.of(
            LlmCall.ANSWER_QUESTION,
            LlmCall.ANSWER_FILES,
            LlmCall.ANSWER_FILE_QUESTION,
            LlmCall.ANSWER_COMPANY_QUESTION,
            LlmCall.ANSWER_REQUIREMENTS,
            LlmCall.ANSWER_COMPLIANCE,
            LlmCall.ANSWER_TEAM,
            LlmCall.ANSWER_CLAUSES,
            LlmCall.ANSWER_INCONSISTENCIES,
            LlmCall.ANSWER_RESULTS,
            LlmCall.ANSWER_SIMILAR_BIDDINGS
    );

    public String name() {
        List<String> parts = new ArrayList<>();
        parts.add(model);
        parts.addAll(labels.values());

        return String.join(" · ", parts);
    }

    public String fileName() {
        return name().replaceAll("[^A-Za-z0-9.]+", "-");
    }

    public List<String> arguments() {
        List<String> arguments = new ArrayList<>();

        for (LlmCall call : LlmCall.values()) {
            String phase = phaseOf(call);
            CallChoice choice = calls.getOrDefault(keyOf(call), new CallChoice(provider, model));

            arguments.add("--ai.calls." + phase + ".provider=" + choice.provider());
            arguments.add("--ai.calls." + phase + ".model=" + choice.model());
        }

        properties.forEach((property, value) -> arguments.add("--" + property + "=" + value));

        return arguments;
    }

    public static Set<String> callKeys() {
        return Arrays.stream(LlmCall.values())
                .map(EvalConfig::keyOf)
                .collect(Collectors.toSet());
    }

    private static String keyOf(LlmCall call) {
        if (ANSWER_CALLS.contains(call)) {
            return ANSWER;
        }

        if (call == LlmCall.READ_WHOLE_FILE || call == LlmCall.READ_CLAUSES || call == LlmCall.READ_INCONSISTENCIES) {
            return READING;
        }

        return phaseOf(call);
    }

    private static String phaseOf(LlmCall call) {
        return call.name()
                .toLowerCase()
                .replace('_', '-');
    }

}
