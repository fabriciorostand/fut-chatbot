package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.costsheet.CostSheetService;
import com.chatbot.licita.domains.costsheet.DescribedCostSheet;
import com.chatbot.licita.domains.requirement.RequirementService;
import com.chatbot.licita.domains.requirement.TeamRoleEntity;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TeamTool implements AssistantTool {

    private static final String NO_TEAM = "Nenhuma exigência de profissionais foi encontrada nos arquivos enviados.";
    private static final String NO_COST_SHEET = "nenhuma planilha deste certame foi enviada";

    private final RequirementService requirementService;
    private final CostSheetService costSheetService;

    @Tool(description = "Lista os profissionais que um certame exige, com quantidade, formação, certificações, experiência e quando comprovar, "
            + "e os cargos da nossa planilha de custos desse certame, para comparar.")
    public String listTeam(@ToolParam(description = BIDDING_NUMBER) int bidding, ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Levantando a equipe exigida");

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> teamOf(chosen, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String teamOf(BiddingFiles bidding, ChatRequestContext chatRequest) {
        List<TeamRoleEntity> roles = requirementService.teamRolesOf(bidding);

        if (roles.isEmpty()) {
            return NO_TEAM;
        }

        roles.stream()
                .map(TeamRoleEntity::document)
                .forEach(chatRequest.getFilePages()::add);

        return "Profissionais exigidos:\n" + describe(roles)
                + "\n\nCargos da nossa planilha de custos:\n" + costSheetRolesOf(bidding, chatRequest);
    }

    private String describe(List<TeamRoleEntity> roles) {
        return roles.stream()
                .map(TeamRoleEntity::describe)
                .collect(Collectors.joining("\n\n"));
    }

    private String costSheetRolesOf(BiddingFiles bidding, ChatRequestContext chatRequest) {
        Optional<DescribedCostSheet> costSheet = costSheetService.teamOf(bidding, chatRequest.getChatId());
        costSheet.map(sheet -> sheet.uploadedFile().getName())
                .ifPresent(chatRequest.getCostSheets()::add);

        return costSheet.map(DescribedCostSheet::description)
                .orElse(NO_COST_SHEET);
    }

}
