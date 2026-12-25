package com.chatbot.licita.domains.uploadedfile.chunk;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

@Component
public class PageSplitter {

    private static final int MAX_CHARACTERS = 500;

    private static final Pattern LINE = Pattern.compile(".{1," + MAX_CHARACTERS + "}");

    public List<String> split(String page) {
        List<String> chunks = new ArrayList<>();
        StringBuilder chunk = new StringBuilder();

        for (String line : linesOf(page)) {
            if (!chunk.isEmpty() && chunk.length() + line.length() >= MAX_CHARACTERS) {
                chunks.add(chunk.toString());
                chunk.setLength(0);
            }

            chunk.append(chunk.isEmpty() ? "" : "\n").append(line);
        }

        if (!chunk.isEmpty()) {
            chunks.add(chunk.toString());
        }

        return chunks;
    }

    private List<String> linesOf(String page) {
        return LINE.matcher(page)
                .results()
                .map(MatchResult::group)
                .filter(line -> !line.isBlank())
                .toList();
    }

}
