package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.challenge.ChallengeDeadline;
import com.chatbot.bula.domains.challenge.ChallengeMaterial;
import com.chatbot.bula.domains.challenge.ChallengePreparer;
import com.chatbot.bula.domains.challenge.ChallengeType;
import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.company.CompanyProfileService;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.rag.SourceFormatter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.core.io.ClassPathResource;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChallengeAnswererTest {

    private static final BiddingFiles BIDDING = new BiddingFiles(null, "Pregão 05/2026", "Pregão 05/2026 - SAAE", List.of());

    private static final List<Message> CONVERSATION = List.of(new UserMessage("impugna a garantia"), new AssistantMessage("O prazo passou. Quer mesmo assim?"));

    private final ChatMemory chatMemory = mock(ChatMemory.class);
    private final ChatModel chatModel = mock(ChatModel.class);
    private final ChallengePreparer preparer = mock(ChallengePreparer.class);
    private final CompanyProfileService companyProfileService = mock(CompanyProfileService.class);
    private final SourceFormatter sourceFormatter = mock(SourceFormatter.class);
    private final BiddingAnswers biddingAnswers = mock(BiddingAnswers.class);
    private final ChatRequestContext context = new ChatRequestContext("redija a petição");

    @Test
    void sendsTheDataOfThePetitionToTheModel() {
        String prompt = promptFor(new ChallengeMaterial(ChallengeType.IMPUGNATION, "- Multa de 50% (edital, p. 31)", List.of(), List.of(),
                new ChallengeDeadline(null, null, "O último dia é 07/01/2027.")), "Art. 156, § 3º");

        assertThat(prompt)
                .contains("Redija o texto completo de impugnação")
                .contains("Certame:\nPregão 05/2026 - SAAE")
                .contains("Empresa:\nTeste Tecnologia Ltda.")
                .contains("Pontos para levar ao órgão:\n- Multa de 50% (edital, p. 31)")
                .contains("Trechos da lei do certame:\nArt. 156, § 3º")
                .contains("Prazo e envio:\nO último dia é 07/01/2027.");
    }

    @Test
    void tellsTheModelWhenThereIsNoPoint() {
        String prompt = promptFor(new ChallengeMaterial(ChallengeType.IMPUGNATION, "", List.of(), List.of(),
                new ChallengeDeadline(null, null, "O último dia é 07/01/2027.")), "");

        assertThat(prompt)
                .contains("Pontos para levar ao órgão:\nnenhum")
                .contains("Trechos da lei do certame:\nnenhum");
    }

    @Test
    void keepsTheSourcesOfAPreviousLegalAnswer() {
        Document legalAnswer = new Document("Art. 164");
        Document provision = new Document("Art. 156, § 3º");
        context.setDocuments(List.of(legalAnswer));

        promptFor(new ChallengeMaterial(ChallengeType.IMPUGNATION, "- Multa de 50%", List.of(), List.of(provision),
                new ChallengeDeadline(null, null, "O último dia é 07/01/2027.")), "Art. 156, § 3º");

        assertThat(context.getDocuments()).containsExactly(legalAnswer, provision);
    }

    @SuppressWarnings("unchecked")
    private String promptFor(ChallengeMaterial material, String provisions) {
        when(preparer.prepare(BIDDING, "redija a petição", CONVERSATION)).thenReturn(material);
        when(companyProfileService.identification()).thenReturn("Teste Tecnologia Ltda.");
        when(sourceFormatter.apply(anyList())).thenReturn(provisions);
        when(biddingAnswers.answer(any(), anyString(), anyList(), anyList(), any())).thenAnswer(call ->
                call.<BiFunction<String, BiddingFiles, Flux<String>>>getArgument(4).apply(call.getArgument(1), BIDDING));
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.stream(any(Prompt.class)))
                .thenReturn(Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("petição"))))));
        context.setChatId(UUID.randomUUID());
        when(chatMemory.get(context.getChatId().toString())).thenReturn(CONVERSATION);
        ChatClient chatClient = ChatClient.builder(chatModel)
                .defaultSystem(new ClassPathResource("ai/prompts/challenge-drafting.st"))
                .build();

        List<String> answer = new ChallengeAnswerer(chatClient, preparer, companyProfileService, sourceFormatter, biddingAnswers, new AnswerStream(), chatMemory)
                .answer(context, "redija a petição", List.of(), List.of())
                .collectList()
                .block();

        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).stream(prompt.capture());
        assertThat(answer).containsExactly("petição");

        return prompt.getValue()
                .getSystemMessage()
                .getText()
                .replace(System.lineSeparator(), "\n");
    }

}
