package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.compliance.Compliance;
import com.chatbot.licita.domains.compliance.ComplianceService;
import com.chatbot.licita.domains.compliance.ReferenceDate;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ComplianceTool implements AssistantTool {

    private static final String TIGHT_RENEWAL = " Não há tempo hábil para renovar certidão vencida até a sessão.";

    private final ComplianceService complianceService;

    @Tool(description = "Confere, requisito por requisito, se a nossa empresa atende ao que um certame exige, com os dados do perfil da empresa. "
            + "Traz a data da sessão, a contagem por situação e o que não atende, o que dá para resolver e o que o perfil não informa.")
    public String checkCompliance(@ToolParam(description = BIDDING_NUMBER) int bidding, ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Conferindo se a empresa atende aos requisitos");

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> complianceOf(chosen, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String complianceOf(BiddingFiles bidding, ChatRequestContext chatRequest) {
        Compliance compliance = complianceService.complianceOf(bidding);
        chatRequest.getFilePages().addAll(compliance.documents());

        return describe(compliance.referenceDate()) + "\n\n" + compliance.describe();
    }

    private String describe(ReferenceDate referenceDate) {
        return referenceDate.note() + (referenceDate.tightForRenewal() ? TIGHT_RENEWAL : "");
    }

}
