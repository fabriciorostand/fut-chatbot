package com.chatbot.licita.domains.clause;

import com.chatbot.licita.rag.ProvisionIndex;
import com.chatbot.licita.rag.SourceFormatter;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ClauseEvaluatorTest {

    private final ChatClient chatClient = mock(ChatClient.class, Answers.RETURNS_DEEP_STUBS);
    private final ProvisionIndex provisionIndex = mock(ProvisionIndex.class);
    private final SourceFormatter sourceFormatter = mock(SourceFormatter.class);
    private final ClauseEvaluator clauseEvaluator = new ClauseEvaluator(chatClient, provisionIndex, sourceFormatter);

    @Test
    void sendsTheExcerptsFoundForTheClausesOnlyOnce() {
        Document article = Document.builder().id("art-82").text("Art. 82.").build();
        when(provisionIndex.search(anyString(), anyList(), anyInt())).thenReturn(List.of(article));
        when(sourceFormatter.apply(List.of(article))).thenReturn("Fonte: Lei 13.303/2016\nArt. 82.");

        clauseEvaluator.evaluate(List.of(
                clause(ClauseTopic.PENALTIES, "Multa de mora de 0,5% ao dia."),
                clause(ClauseTopic.PAYMENT, "Pagamento em 30 dias.")
        ), List.of("13.303/2016"));

        verify(chatClient.prompt()).user("""
                Trechos da lei do certame:
                Fonte: Lei 13.303/2016
                Art. 82.

                Cláusulas:
                1. [Multas e sanções] Multa de mora de 0,5% ao dia.
                2. [Prazo de pagamento] Pagamento em 30 dias.""");
    }

    @Test
    void evaluatesWithoutExcerptsWhenTheLawIsNotInTheBase() {
        clauseEvaluator.evaluate(List.of(clause(ClauseTopic.PAYMENT, "Pagamento em 30 dias.")), List.of());

        verify(chatClient.prompt()).user("""
                Trechos da lei do certame:
                Nenhum trecho de lei disponível.

                Cláusulas:
                1. [Prazo de pagamento] Pagamento em 30 dias.""");
        verifyNoInteractions(provisionIndex);
    }

    private ClauseEntity clause(ClauseTopic topic, String description) {
        ClauseEntity clause = new ClauseEntity();
        clause.setTopic(topic);
        clause.setDescription(description);

        return clause;
    }

}
