package com.chatbot.licita.domains.compliance;

import java.util.List;

public record ReadComparisons(

        List<ReadComparison> comparisons

) {

    public ReadComparisons {
        comparisons = comparisons == null ? List.of() : comparisons;
    }

    public record ReadComparison(int number, ComplianceSituation situation, String reason) {
    }

}
