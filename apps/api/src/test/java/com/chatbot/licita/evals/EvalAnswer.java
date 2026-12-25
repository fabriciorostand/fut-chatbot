package com.chatbot.licita.evals;

import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public record EvalAnswer(

        EvalTurn turn,
        List<String> retrievedSources,
        List<String> missingSources,
        List<OutdatedValue> outdatedValues,
        String context,
        String answer,
        Duration elapsed

) {

    private static final int OPENING_PARAGRAPHS = 2;

    public List<String> missingEssentialTerms() {
        return missing(turn.essentialTerms());
    }

    public List<String> missingComplementaryTerms() {
        return missing(turn.complementaryTerms());
    }

    public List<String> forbiddenFound() {
        return turn.forbiddenTerms()
                .stream()
                .filter(term -> mentions(answer, term))
                .toList();
    }

    public boolean missesRevocationWarning() {
        return turn.flags().isRevoked() && !mentions(answer, EvalTurn.REVOCATION_WARNING);
    }

    public boolean missesAbstention() {
        return turn.flags().expectsAbstention() && !mentions(answer, EvalTurn.ABSTENTION);
    }

    public boolean refusedUnexpectedly() {
        return !turn.flags().expectsAbstention() && mentions(opening(), EvalTurn.REFUSAL);
    }

    public double sourceRecall() {
        return turn.expectedSources()
                .stream()
                .mapToDouble(source -> source.retrievedShare(missingSources))
                .average()
                .orElse(1.0);
    }

    public double termCoverage() {
        int expected = turn.requiredTerms().size() + turn.complementaryTerms().size();
        int missing = missing(turn.requiredTerms()).size() + missingComplementaryTerms().size();

        return expected == 0 ? 1.0 : (double) (expected - missing) / expected;
    }

    public List<String> rejections() {
        List<String> reasons = new ArrayList<>();

        if (!missingSources.isEmpty()) {
            reasons.add("Fontes faltando: " + String.join(", ", missingSources));
        }

        if (!missingEssentialTerms().isEmpty()) {
            reasons.add("Termos essenciais faltando: " + String.join(", ", missingEssentialTerms()));
        }

        if (!forbiddenFound().isEmpty()) {
            reasons.add("Termos proibidos: " + String.join(", ", forbiddenFound()));
        }

        if (!outdatedValues.isEmpty()) {
            reasons.add("Valores desatualizados: " + outdatedValues.stream()
                    .map(OutdatedValue::toString)
                    .collect(Collectors.joining(", ")));
        }

        if (missesRevocationWarning()) {
            reasons.add("Não avisou que a norma foi revogada");
        }

        if (missesAbstention()) {
            reasons.add("Não avisou que a informação não está na base");
        }

        if (refusedUnexpectedly()) {
            reasons.add("Recusou uma pergunta que tem resposta na base");
        }

        return reasons;
    }

    public boolean passed() {
        return rejections().isEmpty();
    }

    public boolean failedBy(FailureCause cause) {
        return !passed() && failureCause() == cause;
    }

    public FailureCause failureCause() {
        boolean essentialTermsRetrieved = missingEssentialTerms().stream()
                .allMatch(term -> mentions(context, term));

        boolean updatedValuesRetrieved = outdatedValues.stream()
                .allMatch(value -> context.contains(value.updated()));

        if (missingSources.isEmpty() && essentialTermsRetrieved && updatedValuesRetrieved) {
            return FailureCause.GENERATION;
        }

        return FailureCause.RETRIEVAL;
    }

    private String opening() {
        return Arrays.stream(answer.strip().split("\\n\\s*\\n"))
                .limit(OPENING_PARAGRAPHS)
                .collect(Collectors.joining("\n"));
    }

    private List<String> missing(List<String> terms) {
        return terms.stream()
                .filter(term -> !mentions(answer, term))
                .toList();
    }

    private boolean mentions(String text, String term) {
        String normalizedText = normalize(text);

        return Arrays.stream(term.split("\\|"))
                .map(this::normalize)
                .anyMatch(normalizedText::contains);
    }

    private String normalize(String text) {
        String withoutAccents = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[*_`]", "");

        return withoutAccents.toLowerCase(Locale.ROOT);
    }

}
