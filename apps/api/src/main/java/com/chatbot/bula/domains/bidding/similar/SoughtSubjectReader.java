package com.chatbot.bula.domains.bidding.similar;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class SoughtSubjectReader {

    private final ChatClient soughtSubjectChatClient;
    private final PromptTemplate soughtSubjectTemplate;

    public String read(String question) {
        return soughtSubjectChatClient.prompt()
                .user(soughtSubjectTemplate.render(Map.of("question", question)))
                .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .call()
                .entity(SoughtSubject.class)
                .subject();
    }

}
