package com.chatbot.bula.domains.message.classification;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class RequestClassifier {

    private static final int PREVIOUS_ANSWER_LENGTH = 500;

    private final ChatClient classificationChatClient;
    private final PromptTemplate requestClassificationTemplate;

    public ClassifiedRequests classify(String question, String previousQuestion, String previousAnswer, boolean hasFiles) {
        String answerBeginning = previousAnswer.substring(0, Math.min(previousAnswer.length(), PREVIOUS_ANSWER_LENGTH));

        Map<String, Object> values = Map.of(
                "question", question,
                "previousQuestion", previousQuestion,
                "previousAnswer", answerBeginning,
                "files", hasFiles ? "sim" : "não"
        );

        return classificationChatClient.prompt()
                .user(requestClassificationTemplate.render(values))
                .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .call()
                .entity(ClassifiedRequests.class);
    }

}
