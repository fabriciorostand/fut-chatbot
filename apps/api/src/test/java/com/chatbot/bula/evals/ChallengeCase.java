package com.chatbot.bula.evals;

import com.chatbot.bula.domains.challenge.ChallengeType;
import com.chatbot.bula.domains.challenge.UnderstoodChallenge;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;

record ChallengeCase(String message, String previousRequest, String previousAnswer, ChallengeType type, List<String> pointKeywords) {

    List<Message> conversation() {
        if (previousRequest == null) {
            return List.of();
        }

        return List.of(new UserMessage(previousRequest), new AssistantMessage(previousAnswer));
    }

    boolean hasTheRightType(UnderstoodChallenge understood) {
        return understood.type() == type;
    }

    boolean hasTheRightPoint(UnderstoodChallenge understood) {
        if (pointKeywords.isEmpty()) {
            return !understood.citesAPoint();
        }

        return understood.citesAPoint() && SavedRequirement.mentionsAny(understood.point(), pointKeywords);
    }

}
