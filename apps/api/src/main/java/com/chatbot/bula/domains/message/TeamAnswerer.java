package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.costsheet.CostSheetService;
import com.chatbot.bula.domains.costsheet.DescribedCostSheet;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.requirement.RequirementService;
import com.chatbot.bula.domains.requirement.TeamRoleEntity;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TeamAnswerer {

    private static final String NO_TEAM = "Não encontrei exigências de profissionais nos arquivos enviados.";
    private static final String NO_COST_SHEET = "nenhuma planilha deste certame foi enviada";

    private final ChatClient teamChatClient;
    private final RequirementService requirementService;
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
        List<TeamRoleEntity> roles = requirementService.teamRolesOf(bidding);

        if (roles.isEmpty()) {
            return Flux.just(NO_TEAM);
        }

        FileAnswer fileAnswer = new FileAnswer();
        fileAnswer.setChunks(roles.stream()
                .map(TeamRoleEntity::document)
                .toList());
        context.getFileAnswers().add(fileAnswer);

        Optional<DescribedCostSheet> costSheet = costSheetService.teamOf(bidding, context.getChatId());
        costSheet.map(sheet -> sheet.uploadedFile().getName())
                .ifPresent(context.getCostSheets()::add);

        String costSheetRoles = costSheet.map(DescribedCostSheet::description)
                .orElse(NO_COST_SHEET);

        ChatClient.ChatClientRequestSpec prompt = teamChatClient.prompt()
                .system(system -> system
                        .param("roles", listOf(roles))
                        .param("costSheetRoles", costSheetRoles))
                .user(question);

        return answerStream.tokensOf(prompt, context, documents -> {})
                .doOnNext(fileAnswer.getText()::append);
    }

    private String listOf(List<TeamRoleEntity> roles) {
        return roles.stream()
                .map(this::describe)
                .collect(Collectors.joining("\n\n"));
    }

    private String describe(TeamRoleEntity role) {
        String quantity = role.getQuantity() == null ? "não fixada" : role.getQuantity();

        return "## " + role.getRole() + " (" + role.reference().citation() + ")\n"
                + "- Quantidade: " + quantity + "\n"
                + "- Qualificações: " + role.getQualifications() + "\n"
                + "- Quando comprovar: " + role.getProofMoment().getLabel();
    }

}
