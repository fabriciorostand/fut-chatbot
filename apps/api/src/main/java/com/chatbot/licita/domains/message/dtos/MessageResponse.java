package com.chatbot.licita.domains.message.dtos;

import java.util.List;

public record MessageResponse(

        String content,
        String progress,
        List<String> sources,
        boolean done

) {

    public static MessageResponse text(String content) {
        return new MessageResponse(content, "", List.of(), false);
    }

    public static MessageResponse progress(String step) {
        return new MessageResponse("", step, List.of(), false);
    }

    public static MessageResponse finished(List<String> sources) {
        return new MessageResponse("", "", sources, true);
    }

}
