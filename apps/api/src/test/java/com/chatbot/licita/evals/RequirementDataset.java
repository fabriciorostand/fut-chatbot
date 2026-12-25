package com.chatbot.licita.evals;

import java.util.List;

record RequirementDataset(

        String file,
        List<ExpectedRequirement> requirements,
        List<AbsentRequirement> absent

) {

    record AbsentRequirement(String id, List<String> keywords, String description) {

        boolean appearsIn(SavedRequirement saved) {
            return SavedRequirement.mentionsAny(saved.description(), keywords);
        }

    }

}
