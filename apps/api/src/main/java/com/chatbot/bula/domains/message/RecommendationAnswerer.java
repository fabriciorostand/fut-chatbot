package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.clause.ClauseEntity;
import com.chatbot.bula.domains.clause.ClauseService;
import com.chatbot.bula.domains.clause.RiskLevel;
import com.chatbot.bula.domains.compliance.Compliance;
import com.chatbot.bula.domains.compliance.ComplianceService;
import com.chatbot.bula.domains.compliance.ReferenceDate;
import com.chatbot.bula.domains.costsheet.CostSheetService;
import com.chatbot.bula.domains.costsheet.DescribedCostSheet;
import com.chatbot.bula.domains.inconsistency.InconsistencyEntity;
import com.chatbot.bula.domains.inconsistency.InconsistencyService;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.requirement.ProofMoment;
import com.chatbot.bula.domains.requirement.RequirementService;
import com.chatbot.bula.domains.requirement.TeamRoleEntity;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class RecommendationAnswerer {

    private static final String NONE = "nenhuma";
    private static final String NO_COST_SHEET = "nenhuma planilha deste certame foi enviada, então não há preço para comparar com o valor estimado";
    private static final String TIGHT_RENEWAL = " Não há tempo hábil para renovar certidão vencida até a sessão.";

    private final ChatClient recommendationChatClient;
    private final ComplianceService complianceService;
    private final RequirementService requirementService;
    private final ClauseService clauseService;
    private final InconsistencyService inconsistencyService;
    private final CostSheetService costSheetService;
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
        Compliance compliance = complianceService.complianceOf(bidding);
        List<TeamRoleEntity> habilitationRoles = habilitationRolesOf(bidding);
        List<ClauseEntity> riskyClauses = riskyClausesOf(bidding);
        List<InconsistencyEntity> inconsistencies = inconsistencyService.inconsistenciesOf(bidding);
        Optional<DescribedCostSheet> costSheet = costSheetService.bidsOf(bidding, context.getChatId());
        costSheet.map(sheet -> sheet.uploadedFile().getName())
                .ifPresent(context.getCostSheets()::add);

        FileAnswer fileAnswer = new FileAnswer();
        fileAnswer.setChunks(documentsOf(compliance, habilitationRoles, riskyClauses, inconsistencies));
        context.getFileAnswers().add(fileAnswer);

        String bids = costSheet.map(DescribedCostSheet::description)
                .orElse(NO_COST_SHEET);

        ChatClient.ChatClientRequestSpec prompt = recommendationChatClient.prompt()
                .system(system -> system
                        .param("bidding", bidding.description())
                        .param("session", describe(compliance.referenceDate()))
                        .param("conference", compliance.describe())
                        .param("habilitationRoles", listOf(habilitationRoles, TeamRoleEntity::describe))
                        .param("clauses", listOf(riskyClauses, this::describe))
                        .param("inconsistencies", listOf(inconsistencies, InconsistencyEntity::describe))
                        .param("bids", bids))
                .user(question);

        return answerStream.tokensOf(prompt, context, documents -> {})
                .doOnNext(fileAnswer.getText()::append);
    }

    private List<TeamRoleEntity> habilitationRolesOf(BiddingFiles bidding) {
        return requirementService.teamRolesOf(bidding)
                .stream()
                .filter(role -> role.getProofMoment() == ProofMoment.HABILITATION)
                .toList();
    }

    private List<ClauseEntity> riskyClausesOf(BiddingFiles bidding) {
        return clauseService.clausesOf(bidding)
                .stream()
                .filter(clause -> clause.getRiskLevel() != RiskLevel.NORMAL)
                .toList();
    }

    private List<Document> documentsOf(Compliance compliance,
                                       List<TeamRoleEntity> roles,
                                       List<ClauseEntity> clauses,
                                       List<InconsistencyEntity> inconsistencies) {
        return Stream.of(
                        compliance.documents().stream(),
                        roles.stream().map(TeamRoleEntity::document),
                        clauses.stream().map(ClauseEntity::document),
                        inconsistencies.stream().flatMap(inconsistency -> inconsistency.documents().stream()))
                .flatMap(Function.identity())
                .toList();
    }

    private String describe(ReferenceDate referenceDate) {
        return referenceDate.note() + (referenceDate.tightForRenewal() ? TIGHT_RENEWAL : "");
    }

    private String describe(ClauseEntity clause) {
        return clause.describe() + " Avaliação: " + clause.getRiskLevel().getLabel() + ".";
    }

    private <T> String listOf(List<T> values, Function<T, String> describer) {
        if (values.isEmpty()) {
            return NONE;
        }

        return values.stream()
                .map(describer)
                .collect(Collectors.joining("\n\n"));
    }

}
