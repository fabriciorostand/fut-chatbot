package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.challenge.ChallengeMaterial;
import com.chatbot.licita.domains.challenge.ChallengePreparer;
import com.chatbot.licita.domains.challenge.ChallengeType;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.company.CompanyProfileService;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.rag.SourceFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChallengeTool implements AssistantTool {

    private static final String NONE = "nenhum";

    private final ChallengePreparer challengePreparer;
    private final CompanyProfileService companyProfileService;
    private final SourceFormatter sourceFormatter;

    @Tool(description = "Reúne o material para redigir uma impugnação do edital ou um pedido de esclarecimento: certame, dados da empresa, "
            + "pontos do edital, trechos da lei do certame, prazo e forma de envio.")
    public String prepareChallenge(@ToolParam(description = BIDDING_NUMBER) int bidding,
                                   @ToolParam(description = "IMPUGNATION para contestar uma regra ilegal, abusiva ou que restringe a disputa. "
                                           + "CLARIFICATION para tirar uma dúvida ou perguntar ao órgão qual informação vale") ChallengeType type,
                                   @ToolParam(required = false, description = "Ponto do edital que o usuário quer levar ao órgão, como exigência de capital social de 20%. "
                                           + "Deixe vazio para usar as cláusulas com indício de ilegalidade, na impugnação, ou as contradições, no esclarecimento") String point,
                                   ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Preparando a petição");

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> materialOf(chosen, type, point, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String materialOf(BiddingFiles bidding, ChallengeType type, String point, ChatRequestContext chatRequest) {
        ChallengeMaterial material = challengePreparer.prepare(bidding, type, point);
        chatRequest.setUsedCompanyProfile(true);
        chatRequest.getFilePages().addAll(material.citablePages());
        chatRequest.getDocuments().addAll(material.provisions());

        return """
                Petição: %s
                Certame: %s
                Empresa: %s
                Prazo e envio: %s

                ## Pontos para levar ao órgão
                %s

                ## Trechos da lei do certame
                %s"""
                .formatted(material.type().getLabel(), bidding.description(), companyProfileService.identification(), material.deadline().notice(),
                        orNone(material.points()), orNone(sourceFormatter.apply(material.provisions())));
    }

    private String orNone(String text) {
        return text.isEmpty() ? NONE : text;
    }

}
