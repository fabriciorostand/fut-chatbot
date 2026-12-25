package com.chatbot.licita.evals;

import com.chatbot.licita.domains.compliance.RequirementComparison;

import java.util.List;

record ExpectedCompliance(

        String id,
        String category,
        List<String> keywords,
        List<String> situations

) {

    boolean describes(RequirementComparison comparison) {
        return category.equals(comparison.requirement().getCategory().name())
                && SavedRequirement.mentionsAny(comparison.requirement().getDescription(), keywords);
    }

    boolean accepts(RequirementComparison comparison) {
        return situations.contains(comparison.situation().name());
    }

}
