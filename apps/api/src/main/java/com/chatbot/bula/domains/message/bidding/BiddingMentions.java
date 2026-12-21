package com.chatbot.bula.domains.message.bidding;

import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class BiddingMentions {

    private final ChatClient biddingMentionChatClient;
    private final PromptTemplate biddingMentionTemplate;

    public List<BiddingFiles> in(String question, List<BiddingFiles> biddings) {
        int count = biddings.size();
        List<Integer> listed = IntStream.range(0, count)
                .boxed()
                .toList();
        List<Integer> reversed = IntStream.range(0, count)
                .map(position -> count - 1 - position)
                .boxed()
                .toList();

        Set<Integer> mentioned = mentioned(question, biddings, listed);
        Set<Integer> mentionedInReverse = mentioned(question, biddings, reversed);

        if (!mentioned.equals(mentionedInReverse)) {
            return List.of();
        }

        return mentioned.stream()
                .map(biddings::get)
                .toList();
    }

    private Set<Integer> mentioned(String question, List<BiddingFiles> biddings, List<Integer> order) {
        String list = IntStream.range(0, order.size())
                .mapToObj(position -> BiddingLetter.values()[position] + ") " + biddings.get(order.get(position)).description())
                .collect(Collectors.joining("\n"));

        MentionedBiddings mentions = biddingMentionChatClient.prompt()
                .user(biddingMentionTemplate.render(Map.of("biddings", list, "question", question)))
                .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .call()
                .entity(MentionedBiddings.class);

        if (mentions.all()) {
            return new TreeSet<>(order);
        }

        return mentions.cited()
                .stream()
                .map(BiddingLetter::ordinal)
                .filter(position -> position < order.size())
                .map(order::get)
                .collect(Collectors.toCollection(TreeSet::new));
    }

}
