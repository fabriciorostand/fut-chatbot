package com.chatbot.licita.evals;

import com.chatbot.licita.domains.challenge.ChallengeDeadline;
import com.chatbot.licita.domains.challenge.ChallengeType;

import java.util.List;

record DeadlineCase(String file, ChallengeType type, int businessDays, List<Integer> pages, List<String> channelKeywords) {

    boolean matches(ChallengeDeadline deadline) {
        return deadline.reference() != null
                && pages.contains(deadline.reference().page())
                && deadline.notice().contains("até " + businessDays + " dias úteis")
                && SavedRequirement.mentionsAny(deadline.notice(), channelKeywords);
    }

}
