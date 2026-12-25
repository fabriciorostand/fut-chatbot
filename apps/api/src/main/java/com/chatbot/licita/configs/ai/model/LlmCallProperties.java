package com.chatbot.licita.configs.ai.model;

import com.chatbot.licita.configs.langfuse.LlmCall;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "ai")
public record LlmCallProperties(

        Map<LlmCall, LlmCallSettings> calls

) {

    public LlmCallProperties {
        List<LlmCall> missing = Arrays.stream(LlmCall.values())
                .filter(call -> !calls.containsKey(call))
                .toList();

        if (!missing.isEmpty()) {
            throw new IllegalStateException("Configure provider and model in ai.calls for " + missing);
        }
    }

    public LlmCallSettings settingsOf(LlmCall call) {
        return calls.get(call);
    }

}
