package com.chatbot.licita.domains.guard;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import com.chatbot.licita.configs.ai.InputGuardProperties;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class InputGuard {

    private final HuggingFaceTokenizer inputGuardTokenizer;
    private final OrtSession inputGuardSession;
    private final InputGuardProperties properties;

    public boolean blocks(String message) {
        return injectionRisk(message) >= properties.blockingRisk();
    }

    @SneakyThrows(OrtException.class)
    public double injectionRisk(String message) {
        Encoding encoding = inputGuardTokenizer.encode(message);

        try (OnnxTensor ids = tensorOf(encoding.getIds());
             OnnxTensor mask = tensorOf(encoding.getAttentionMask());
             OrtSession.Result result = inputGuardSession.run(Map.of("input_ids", ids, "attention_mask", mask))) {
            float[][] scores = (float[][]) result.get(0).getValue();

            return probabilityOfInjection(scores[0]);
        }
    }

    private OnnxTensor tensorOf(long[] values) throws OrtException {
        return OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), new long[][]{values});
    }

    private double probabilityOfInjection(float[] scores) {
        double safe = scores[0];
        double injection = scores[1];

        return 1 / (1 + Math.exp(safe - injection));
    }

}
