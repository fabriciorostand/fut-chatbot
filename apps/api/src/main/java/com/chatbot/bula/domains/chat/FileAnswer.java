package com.chatbot.bula.domains.chat;

import lombok.Getter;
import lombok.Setter;
import org.springframework.ai.document.Document;

import java.util.List;

@Getter
@Setter
public class FileAnswer {

    private final StringBuilder text = new StringBuilder();
    private List<Document> chunks = List.of();

}
