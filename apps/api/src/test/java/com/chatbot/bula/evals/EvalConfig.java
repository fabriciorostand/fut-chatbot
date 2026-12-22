package com.chatbot.bula.evals;

import com.chatbot.bula.configs.langfuse.LlmCall;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public record EvalConfig(

        String provider,
        String model,
        Map<String, CallChoice> calls,
        Map<String, String> labels,
        Map<String, String> properties

) {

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
            CallChoice choice = calls.getOrDefault(phase, new CallChoice(provider, model));

            arguments.add("--ai.calls." + phase + ".provider=" + choice.provider());
            arguments.add("--ai.calls." + phase + ".model=" + choice.model());
        }

        properties.forEach((property, value) -> arguments.add("--" + property + "=" + value));

        return arguments;
    }

    private String phaseOf(LlmCall call) {
        return call.name()
                .toLowerCase()
                .replace('_', '-');
    }

}
