package com.chatbot.licita.evals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public record EvalTurn(

        String question,
        String intent,
        Flags flags,
        List<ExpectedSource> expectedSources,
        List<String> essentialTerms,
        List<String> complementaryTerms,
        List<String> forbiddenTerms

) {

    public static final String REVOCATION_WARNING = "revogada|revogação|revogou";
    public static final String ABSTENTION =
            "não foi localizad|não localizei|não encontrei|não foi encontrad|não consta|não há previsão|não existe|não possui|não prevê";
    public static final String REFUSAL =
            "não contém|não contêm|não foi localizad|não localizei|não encontrei|não foi encontrad|não consta|não está presente|não é possível responder|não há informaç";

    public boolean multiSource() {
        return expectedSources.size() > 1;
    }

    public List<String> expectedProvisions() {
        return expectedSources.stream()
                .flatMap(source -> source.provisions().stream())
                .toList();
    }

    public List<String> mandatoryTerms() {
        List<String> mandatory = new ArrayList<>();

        if (flags.isRevoked()) {
            mandatory.add(REVOCATION_WARNING);
        }

        if (flags.expectsAbstention()) {
            mandatory.add(ABSTENTION);
        }

        return mandatory;
    }

    public List<String> requiredTerms() {
        return Stream.concat(essentialTerms.stream(), mandatoryTerms().stream())
                .toList();
    }

    public Map<String, List<String>> expectedOutput() {
        return Map.of(
                "expectedSources", expectedProvisions(),
                "essentialTerms", requiredTerms(),
                "complementaryTerms", complementaryTerms,
                "forbiddenTerms", forbiddenTerms
        );
    }

    public record Flags(boolean isRevoked, boolean isAmbiguous, boolean expectsAbstention, boolean isColloquial) {
    }

}
