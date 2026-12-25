package com.chatbot.licita.domains.clause;

import java.util.List;

public record ReadEvaluations(

        List<ReadEvaluation> evaluations

) {

    public ReadEvaluations {
        evaluations = evaluations == null ? List.of() : evaluations;
    }

    public record ReadEvaluation(int number, String reason, String legalBasis, RiskLevel riskLevel) {
    }

}
