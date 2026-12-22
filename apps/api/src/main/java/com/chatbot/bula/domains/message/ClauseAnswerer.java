package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.clause.ClauseEntity;
import com.chatbot.bula.domains.clause.ClauseService;
import com.chatbot.bula.domains.clause.ClauseTopic;
import com.chatbot.bula.domains.clause.RiskLevel;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ClauseAnswerer {

    private static final String NO_CLAUSES = "Não encontrei cláusulas de custo ou risco nos arquivos enviados.";
    private static final String NONE = "nenhuma";

    private final ChatClient clausesChatClient;
    private final ClauseService clauseService;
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
        List<ClauseEntity> clauses = clauseService.clausesOf(bidding);

        if (clauses.isEmpty()) {
            return Flux.just(NO_CLAUSES);
        }

        FileAnswer fileAnswer = new FileAnswer();
        fileAnswer.setChunks(clauses.stream()
                .map(ClauseEntity::document)
                .toList());
        context.getFileAnswers().add(fileAnswer);

        ChatClient.ChatClientRequestSpec prompt = clausesChatClient.prompt()
                .system(system -> system
                        .param("illegalClauses", listOf(clauses, RiskLevel.ILLEGAL_SIGN))
                        .param("heavyClauses", listOf(clauses, RiskLevel.HEAVY))
                        .param("normalClauses", listOf(clauses, RiskLevel.NORMAL))
                        .param("absentTopics", absentTopicsOf(clauses)))
                .user(question);

        return answerStream.tokensOf(prompt, context, documents -> {})
                .doOnNext(fileAnswer.getText()::append);
    }

    private String listOf(List<ClauseEntity> clauses, RiskLevel riskLevel) {
        String listed = clauses.stream()
                .filter(clause -> clause.getRiskLevel() == riskLevel)
                .map(this::describe)
                .collect(Collectors.joining("\n"));

        return listed.isEmpty() ? NONE : listed;
    }

    private String describe(ClauseEntity clause) {
        String legalBasis = clause.getRiskLevel() == RiskLevel.ILLEGAL_SIGN ? " Fundamento: " + clause.getLegalBasis() + "." : "";

        return "- " + clause.getTopic().getLabel() + " (" + clause.reference().citation() + "): "
                + clause.getDescription() + " Motivo: " + clause.getRiskReason()
                + legalBasis;
    }

    private String absentTopicsOf(List<ClauseEntity> clauses) {
        List<ClauseTopic> present = clauses.stream()
                .map(ClauseEntity::getTopic)
                .toList();
        String absent = Arrays.stream(ClauseTopic.values())
                .filter(topic -> !present.contains(topic))
                .map(ClauseTopic::getLabel)
                .collect(Collectors.joining(", "));

        return absent.isEmpty() ? NONE : absent;
    }

}
