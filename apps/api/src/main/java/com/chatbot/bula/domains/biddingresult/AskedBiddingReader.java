package com.chatbot.bula.domains.biddingresult;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class AskedBiddingReader {

    private static final int LAST_MESSAGES = 4;
    private static final int MESSAGE_LENGTH = 3000;

    private final ChatClient publishedBiddingChatClient;
    private final PromptTemplate askedBiddingTemplate;

    public AskedBidding read(String question, List<Message> conversation, List<BiddingEntity> previousBiddings) {
        Map<String, Object> values = Map.of(
                "question", question,
                "conversation", describe(conversation, previousBiddings)
        );

        return publishedBiddingChatClient.prompt()
                .user(askedBiddingTemplate.render(values))
                .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .call()
                .entity(AskedBidding.class);
    }

    private String describe(List<Message> conversation, List<BiddingEntity> previousBiddings) {
        if (conversation.isEmpty()) {
            return "nenhuma";
        }

        Stream<String> messages = conversation.stream()
                .skip(Math.max(0, conversation.size() - LAST_MESSAGES))
                .map(message -> (message.getMessageType() == MessageType.USER ? "Usuário: " : "Assistente: ") + beginningOf(message.getText()));
        Stream<String> biddings = previousBiddings.stream()
                .filter(bidding -> bidding.getPncpNumber() != null)
                .map(bidding -> "Licitação da última resposta: " + bidding.label() + ", PNCP " + bidding.getPncpNumber());

        return Stream.concat(messages, biddings)
                .collect(Collectors.joining("\n"));
    }

    private String beginningOf(String text) {
        return text.substring(0, Math.min(text.length(), MESSAGE_LENGTH));
    }

}
