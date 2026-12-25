package com.chatbot.licita.domains.compliance;

import org.springframework.ai.document.Document;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record Compliance(ReferenceDate referenceDate, List<RequirementComparison> comparisons) {

    private static final List<ComplianceSituation> PROBLEMS = List.of(
            ComplianceSituation.FAILS,
            ComplianceSituation.RESOLVABLE,
            ComplianceSituation.NO_PROFILE_DATA
    );

    public List<Document> documents() {
        return comparisons.stream()
                .map(comparison -> comparison.requirement().document())
                .toList();
    }

    public String describe() {
        Map<ComplianceSituation, List<RequirementComparison>> bySituation = comparisons.stream()
                .collect(Collectors.groupingBy(RequirementComparison::situation,
                        () -> new EnumMap<>(ComplianceSituation.class),
                        Collectors.toList()));
        String count = bySituation.entrySet()
                .stream()
                .map(entry -> "- " + entry.getKey().getLabel() + ": " + entry.getValue().size())
                .collect(Collectors.joining("\n"));
        String problems = PROBLEMS.stream()
                .filter(bySituation::containsKey)
                .map(situation -> sectionOf(situation, bySituation.get(situation)))
                .collect(Collectors.joining("\n\n"));

        return "## Contagem\n" + count + "\n\n" + problems;
    }

    private String sectionOf(ComplianceSituation situation, List<RequirementComparison> comparisons) {
        String items = comparisons.stream()
                .map(comparison -> "- " + comparison.requirement().getDescription() + " Motivo: " + comparison.reason()
                        + " (" + comparison.requirement().reference().citation() + ")")
                .collect(Collectors.joining("\n"));

        return "## " + situation.getLabel() + "\n" + items;
    }

}
