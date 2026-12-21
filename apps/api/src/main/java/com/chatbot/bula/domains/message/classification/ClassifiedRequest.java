package com.chatbot.bula.domains.message.classification;

public record ClassifiedRequest(

        String excerpt,
        RequestCategory category

) {
}
