package com.chatbot.licita.domains.bidding.similar;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.BiddingIndex;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SimilarBiddingFinderTest {

    private static final List<UUID> EXCLUDED = List.of(UUID.randomUUID());

    private final BiddingIndex biddingIndex = mock(BiddingIndex.class);
    private final ChatClient chatClient = mock(ChatClient.class, Answers.RETURNS_DEEP_STUBS);
    private final SimilarBiddingFinder finder = new SimilarBiddingFinder(biddingIndex, chatClient, new PromptTemplate("{wanted}\n{biddings}"));

    @Test
    void returnsTheChosenBiddingsInTheOrderOfTheModel() {
        BiddingEntity cleaning = bidding("Limpeza predial");
        BiddingEntity meals = bidding("Merenda");
        BiddingEntity conservation = bidding("Conservação de prédios");
        when(biddingIndex.closestTo("Limpeza", EXCLUDED, 20)).thenReturn(List.of(cleaning, meals, conservation));
        modelChooses(3, 1, 3, 0, 4);

        assertThat(finder.find("Limpeza", EXCLUDED)).containsExactly(conservation, cleaning);
        verify(chatClient.prompt()).user(argThat((String prompt) -> prompt.lines()
                .toList()
                .equals(List.of("Limpeza", "1. Limpeza predial", "2. Merenda", "3. Conservação de prédios"))));
    }

    @Test
    void doesNotAskTheModelWithoutCandidates() {
        when(biddingIndex.closestTo("Limpeza", EXCLUDED, 20)).thenReturn(List.of());

        assertThat(finder.find("Limpeza", EXCLUDED)).isEmpty();
        verifyNoInteractions(chatClient);
    }

    @SuppressWarnings("unchecked")
    private void modelChooses(int... numbers) {
        List<SimilarBidding> chosen = IntStream.of(numbers)
                .mapToObj(number -> new SimilarBidding("", number))
                .toList();

        when(chatClient.prompt().user(anyString()).advisors(any(Consumer.class)).call().entity(SimilarBiddings.class))
                .thenReturn(new SimilarBiddings(chosen));
    }

    private BiddingEntity bidding(String object) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setId(UUID.randomUUID());
        bidding.setObject(object);

        return bidding;
    }

}
