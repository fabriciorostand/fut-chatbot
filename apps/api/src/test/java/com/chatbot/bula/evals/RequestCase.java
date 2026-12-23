package com.chatbot.bula.evals;

import com.chatbot.bula.domains.message.classification.RequestCategory;

import java.util.List;

public record RequestCase(

        String message,
        String previousQuestion,
        String previousAnswer,
        List<RequestCategory> expected

) {

    public RequestCase {
        previousQuestion = previousQuestion == null ? "" : previousQuestion;
    }
}
