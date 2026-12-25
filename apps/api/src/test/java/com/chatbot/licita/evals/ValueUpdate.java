package com.chatbot.licita.evals;

import org.springframework.ai.document.Document;

public record ValueUpdate(Document document, String original, String updated, String updatedInWords) {

    public String updatedTerm() {
        return updated + "|" + updatedInWords;
    }

}
