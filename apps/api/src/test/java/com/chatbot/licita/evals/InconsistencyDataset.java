package com.chatbot.licita.evals;

import java.util.List;

record InconsistencyDataset(

        String file,
        List<ExpectedInconsistency> inconsistencies

) {

    record ExpectedInconsistency(String id, List<String> keywords, List<Integer> pages, String description) {

        boolean describes(SavedInconsistency saved) {
            return SavedRequirement.mentionsAny(saved.text(), keywords);
        }

        boolean citesTheRightPages(SavedInconsistency saved) {
            return saved.pages().stream().anyMatch(pages::contains);
        }

    }

}
