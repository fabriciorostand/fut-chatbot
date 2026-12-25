package com.chatbot.licita.evals;

import java.util.List;

record ClauseDataset(

        String file,
        List<ExpectedClause> clauses

) {

    record ExpectedClause(String id, List<String> topics, List<String> keywords, List<Integer> pages, String description,
                          String risk) {

        boolean describes(SavedClause saved) {
            return topics.contains(saved.topic()) && SavedRequirement.mentionsAny(saved.description(), keywords);
        }

        boolean citesTheRightPage(SavedClause saved) {
            return pages.contains(saved.page());
        }

        boolean hasTheRightRisk(SavedClause saved) {
            return risk == null || risk.equals(saved.riskLevel());
        }

    }

}
