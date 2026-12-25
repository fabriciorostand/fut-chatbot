package com.chatbot.bula.domains.assistant.tools;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.company.CompanyProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CompanyTool implements AssistantTool {

    private final CompanyProfileService companyProfileService;

    @Tool(description = "Traz o perfil da nossa empresa: identificação, porte, receita, regime tributário, balanço, CNAEs, atestados de capacidade técnica "
            + "e certidões com a validade em relação à data de hoje.")
    public String readCompanyProfile(ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Consultando o perfil da empresa");
        chatRequest.setUsedCompanyProfile(true);

        return companyProfileService.describe();
    }

}
