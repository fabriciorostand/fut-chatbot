package com.chatbot.licita.rag;

import java.util.List;

public record QuestionReferences(

        List<LegalCitation> citations,
        List<String> documentNames

) {
}
