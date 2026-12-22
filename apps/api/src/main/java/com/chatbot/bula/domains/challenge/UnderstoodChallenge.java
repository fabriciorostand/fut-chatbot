package com.chatbot.bula.domains.challenge;

public record UnderstoodChallenge(ChallengeType type, String point) {

    public boolean citesAPoint() {
        return point != null && !point.isBlank();
    }

}
