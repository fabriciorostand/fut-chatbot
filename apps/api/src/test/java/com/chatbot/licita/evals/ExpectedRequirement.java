package com.chatbot.licita.evals;

import java.util.List;

record ExpectedRequirement(

        String id,
        String category,
        List<Integer> pages,
        List<String> keywords,
        String description

) {

    boolean describes(SavedRequirement saved) {
        return category.equals(saved.category()) && SavedRequirement.mentionsAny(saved.description(), keywords);
    }

    boolean citesTheRightPage(SavedRequirement saved) {
        return pages.contains(saved.page());
    }

}
