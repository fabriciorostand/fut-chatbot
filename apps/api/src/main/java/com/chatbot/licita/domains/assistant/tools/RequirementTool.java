package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.requirement.RequirementCategory;
import com.chatbot.licita.domains.requirement.RequirementEntity;
import com.chatbot.licita.domains.requirement.RequirementService;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class RequirementTool implements AssistantTool {

    private static final String NO_REQUIREMENTS = "Nenhum requisito de participação foi encontrado nos arquivos enviados.";

    private final RequirementService requirementService;

    @Tool(description = "Lista todos os requisitos de participação e habilitação de um certame: documentos, certidões, atestados, índices e declarações. "
            + "Só lista o que o edital pede, sem dizer se a empresa atende.")
    public String listRequirements(@ToolParam(description = BIDDING_NUMBER) int bidding, ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Levantando os requisitos do edital");

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> requirementsOf(chosen, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String requirementsOf(BiddingFiles bidding, ChatRequestContext chatRequest) {
        List<RequirementEntity> requirements = requirementService.requirementsOf(bidding);
        requirements.stream()
                .map(RequirementEntity::document)
                .forEach(chatRequest.getFilePages()::add);

        return requirements.isEmpty() ? NO_REQUIREMENTS : describe(requirements);
    }

    private String describe(List<RequirementEntity> requirements) {
        Map<RequirementCategory, List<RequirementEntity>> byCategory = requirements.stream()
                .collect(Collectors.groupingBy(RequirementEntity::getCategory,
                        () -> new EnumMap<>(RequirementCategory.class),
                        Collectors.toList()));

        return byCategory.entrySet()
                .stream()
                .map(entry -> sectionOf(entry.getKey(), entry.getValue()))
                .collect(Collectors.joining("\n\n"));
    }

    private String sectionOf(RequirementCategory category, List<RequirementEntity> requirements) {
        String items = requirements.stream()
                .map(requirement -> "- " + requirement.getDescription() + " (" + requirement.reference().citation() + ")")
                .collect(Collectors.joining("\n"));

        return "## " + category.getLabel() + "\n" + items;
    }

}
