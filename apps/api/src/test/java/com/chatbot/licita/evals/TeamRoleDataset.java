package com.chatbot.licita.evals;

import java.util.List;
import java.util.stream.Stream;

record TeamRoleDataset(

        String file,
        List<ExpectedTeamRole> roles,
        List<AbsentTeamRole> absent

) {

    record ExpectedTeamRole(String id,
                            List<String> keywords,
                            List<String> qualificationKeywords,
                            String proofMoment,
                            List<Integer> pages) {

        boolean describes(SavedTeamRole saved) {
            return SavedRequirement.mentionsAny(saved.role(), keywords);
        }

        List<String> problemsOf(SavedTeamRole saved) {
            List<String> missingQualifications = qualificationKeywords.stream()
                    .filter(keyword -> !SavedRequirement.mentionsAny(saved.qualifications(), List.of(keyword)))
                    .map(keyword -> "qualificação sem \"" + keyword + "\"")
                    .toList();
            List<String> moment = proofMoment.equals(saved.proofMoment()) ? List.of() : List.of("comprovação " + saved.proofMoment() + ", esperado " + proofMoment);
            List<String> page = pages.contains(saved.page()) ? List.of() : List.of("p. " + saved.page() + ", esperado " + pages);

            return Stream.of(missingQualifications, moment, page)
                    .flatMap(List::stream)
                    .toList();
        }

    }

    record AbsentTeamRole(String id, List<String> keywords, String description) {

        boolean appearsIn(SavedTeamRole saved) {
            return SavedRequirement.mentionsAny(saved.role(), keywords);
        }

    }

}
