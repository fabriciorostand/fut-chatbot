package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.inconsistency.InconsistencyEntity;
import com.chatbot.bula.domains.inconsistency.InconsistencyService;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class InconsistencyAnswerer {

    private static final String NO_INCONSISTENCIES = "Não encontrei inconsistências que afetem a proposta nos arquivos enviados.";
    private static final String CLARIFICATION_NOTICE = "\n\nVale pedir esclarecimento ao órgão sobre esses pontos antes da sessão.";

    private final ChatClient inconsistenciesChatClient;
    private final InconsistencyService inconsistencyService;
    private final BiddingAnswers biddingAnswers;
    private final AnswerStream answerStream;

    public Flux<String> answer(ChatRequestContext context,
                               String question,
                               List<UploadedFileEntity> messageFiles,
                               List<UUID> previousBiddingIds) {
        return biddingAnswers.answer(context, question, messageFiles, previousBiddingIds,
                (asked, bidding) -> answerAbout(context, asked, bidding));
    }

    private Flux<String> answerAbout(ChatRequestContext context, String question, BiddingFiles bidding) {
        List<InconsistencyEntity> inconsistencies = inconsistencyService.inconsistenciesOf(bidding);

        if (inconsistencies.isEmpty()) {
            return Flux.just(NO_INCONSISTENCIES);
        }

        FileAnswer fileAnswer = new FileAnswer();
        fileAnswer.setChunks(inconsistencies.stream()
                .flatMap(inconsistency -> inconsistency.documents().stream())
                .toList());
        context.getFileAnswers().add(fileAnswer);

        ChatClient.ChatClientRequestSpec prompt = inconsistenciesChatClient.prompt()
                .system(system -> system.param("inconsistencies", listOf(inconsistencies)))
                .user(question);

        return answerStream.tokensOf(prompt, context, documents -> {})
                .concatWith(Flux.just(CLARIFICATION_NOTICE))
                .doOnNext(fileAnswer.getText()::append);
    }

    private String listOf(List<InconsistencyEntity> inconsistencies) {
        return inconsistencies.stream()
                .map(this::describe)
                .collect(Collectors.joining("\n\n"));
    }

    private String describe(InconsistencyEntity inconsistency) {
        String otherSide = inconsistency.hasOtherSide()
                ? "\n- Outro trecho (" + inconsistency.otherReference().citation() + "): " + inconsistency.getOtherExcerpt()
                : "";

        return "## " + inconsistency.getDescription() + "\n"
                + "- Trecho (" + inconsistency.reference().citation() + "): " + inconsistency.getExcerpt()
                + otherSide + "\n"
                + "- Efeito na proposta: " + inconsistency.getProposalEffect();
    }

}
