package com.chatbot.bula.domains.uploadedfile.identification;

import com.chatbot.bula.exceptions.FileIdentificationException;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class IdentificationModel {

    private final ChatClient identificationChatClient;
    private final PromptTemplate documentStartTemplate;
    private final PromptTemplate biddingDetailsTemplate;
    private final PromptTemplate estimatedValueTemplate;
    private final PromptTemplate sameAgencyTemplate;

    public DocumentStart findDocumentStart(String pages) {
        return ask(documentStartTemplate, Map.of("pages", pages), DocumentStart.class);
    }

    public ExtractedBidding extractBidding(String text) {
        return ask(biddingDetailsTemplate, Map.of("text", text), ExtractedBidding.class);
    }

    public EstimatedValue findEstimatedValue(String passages) {
        return ask(estimatedValueTemplate, Map.of("passages", passages), EstimatedValue.class);
    }

    public boolean isSameAgency(String first, String second) {
        return ask(sameAgencyTemplate, Map.of("first", first, "second", second), SameAgency.class).same();
    }

    private <T> T ask(PromptTemplate template, Map<String, Object> values, Class<T> answerType) {
        try {
            T answer = identificationChatClient.prompt()
                    .user(template.render(values))
                    .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                    .call()
                    .entity(answerType);

            return Objects.requireNonNull(answer);
        } catch (RuntimeException exception) {
            throw new FileIdentificationException("O modelo não conseguiu identificar o arquivo", exception);
        }
    }

}
