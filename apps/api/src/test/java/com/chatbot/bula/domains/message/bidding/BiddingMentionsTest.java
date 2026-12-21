package com.chatbot.bula.domains.message.bidding;

import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BiddingMentionsTest {

    private final ChatClient chatClient = mock(ChatClient.class, Answers.RETURNS_DEEP_STUBS);
    private final BiddingMentions biddingMentions = new BiddingMentions(chatClient, new PromptTemplate("{biddings}\n{question}"));

    private final BiddingFiles linhares = biddingFiles("Pregão 5/2026 - SAAE de Linhares");
    private final BiddingFiles senate = biddingFiles("Pregão 90066/2026 - Senado Federal");

    @Test
    void asksInBothOrdersAndKeepsTheBiddingCitedInBoth() {
        modelAnswers(new MentionedBiddings(List.of(BiddingLetter.B), false), new MentionedBiddings(List.of(BiddingLetter.A), false));

        assertThat(biddingMentions.in("E o Senado?", List.of(linhares, senate))).containsExactly(senate);
        assertThat(promptsSent()).containsExactly(
                "A) Pregão 5/2026 - SAAE de Linhares\nB) Pregão 90066/2026 - Senado Federal\nE o Senado?",
                "A) Pregão 90066/2026 - Senado Federal\nB) Pregão 5/2026 - SAAE de Linhares\nE o Senado?"
        );
    }

    @Test
    void ignoresTheAnswerWhenTheOrderChangesIt() {
        modelAnswers(new MentionedBiddings(List.of(BiddingLetter.A), false), new MentionedBiddings(List.of(BiddingLetter.A), false));

        assertThat(biddingMentions.in("Precisa de visita técnica?", List.of(linhares, senate))).isEmpty();
    }

    @Test
    void returnsAllBiddingsWhenTheMessageAsksAboutAllOfThem() {
        modelAnswers(new MentionedBiddings(List.of(), true), new MentionedBiddings(List.of(), true));

        assertThat(biddingMentions.in("Qual a data de cada um?", List.of(linhares, senate))).containsExactly(linhares, senate);
    }

    private List<String> promptsSent() {
        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(chatClient.prompt(), atLeastOnce()).user(prompts.capture());

        return prompts.getAllValues()
                .stream()
                .filter(prompt -> !prompt.isEmpty())
                .map(prompt -> prompt.replace(System.lineSeparator(), "\n"))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private void modelAnswers(MentionedBiddings first, MentionedBiddings second) {
        when(chatClient.prompt().user(anyString()).advisors(any(Consumer.class)).call().entity(MentionedBiddings.class))
                .thenReturn(first, second);
    }

    private BiddingFiles biddingFiles(String description) {
        return new BiddingFiles(null, description, description, List.of(UUID.randomUUID()));
    }

}
