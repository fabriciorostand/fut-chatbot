package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.company.CompanyProfileService;
import com.chatbot.licita.domains.company.CompanySubject;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CompanyTool implements AssistantTool {

    private final CompanyProfileService companyProfileService;

    @Tool(description = "Traz do perfil da nossa empresa só os assuntos pedidos: identificação, finanças, atividades, certidões e atestados.")
    public String readCompanyProfile(
            @ToolParam(description = "Só os assuntos necessários para responder. "
                    + "IDENTIFICATION: nome, CNPJ, cidade, funcionários, regime tributário e se é microempresa ou empresa de pequeno porte. "
                    + "FINANCES: receita anual e balanço, com índices e patrimônio líquido. "
                    + "ACTIVITIES: CNAEs. "
                    + "CERTIFICATES: certidões, com a validade em relação à data de hoje. "
                    + "ATTESTATIONS: atestados de capacidade técnica") List<CompanySubject> subjects,
            ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Consultando o perfil da empresa");
        chatRequest.setUsedCompanyProfile(true);

        return companyProfileService.describe(subjects);
    }

}
