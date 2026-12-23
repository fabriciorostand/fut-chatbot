package com.chatbot.bula.domains.message.classification;

import java.util.List;
import java.util.stream.Collectors;

public record ClassifiedRequests(

        List<ClassifiedRequest> requests

) {

    public ClassifiedRequests {
        requests = requests == null ? List.of() : requests;
    }

    public List<RequestCategory> categories() {
        return requests.stream()
                .map(ClassifiedRequest::category)
                .distinct()
                .toList();
    }

    public List<RequestCategory> unavailable() {
        return categories()
                .stream()
                .filter(category -> !category.isAvailable())
                .toList();
    }

    public boolean hasNoDefinedRequest() {
        return categories()
                .stream()
                .allMatch(category -> category == RequestCategory.OTHER);
    }

    public boolean usesKnowledgeBase() {
        return categories().contains(RequestCategory.LEGAL) || hasNoDefinedRequest();
    }

    public boolean asksAboutFiles() {
        return categories().contains(RequestCategory.DOCUMENT_QUESTION);
    }

    public boolean asksForRequirements() {
        return categories().contains(RequestCategory.REQUIREMENTS);
    }

    public boolean asksAboutCompliance() {
        return categories().contains(RequestCategory.COMPLIANCE);
    }

    public boolean asksAboutTeam() {
        return categories().contains(RequestCategory.TEAM);
    }

    public boolean asksAboutClauses() {
        return categories().contains(RequestCategory.CLAUSES_AND_RISKS);
    }

    public boolean asksAboutInconsistencies() {
        return categories().contains(RequestCategory.INCONSISTENCIES);
    }

    public boolean asksForChallenge() {
        return categories().contains(RequestCategory.CHALLENGE);
    }

    public boolean asksAboutCosts() {
        return categories().contains(RequestCategory.COSTS);
    }

    public boolean asksForRecommendation() {
        return categories().contains(RequestCategory.RECOMMENDATION);
    }

    public boolean asksAboutResults() {
        return categories().contains(RequestCategory.PAST_RESULTS);
    }

    public boolean asksAboutCompany() {
        return categories().contains(RequestCategory.COMPANY_PROFILE);
    }

    public String partAbout(RequestCategory category, String message) {
        if (categories().size() == 1) {
            return message;
        }

        return requests.stream()
                .filter(request -> request.category() == category)
                .map(ClassifiedRequest::excerpt)
                .collect(Collectors.joining(" "));
    }

}
