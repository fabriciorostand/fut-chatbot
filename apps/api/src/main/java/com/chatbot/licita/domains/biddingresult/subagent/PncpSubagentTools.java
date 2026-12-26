package com.chatbot.licita.domains.biddingresult.subagent;

import com.chatbot.licita.domains.biddingresult.BiddingOutcome;
import com.chatbot.licita.domains.biddingresult.BiddingResultService;
import com.chatbot.licita.domains.biddingresult.OutcomeStatus;
import com.chatbot.licita.domains.biddingresult.pncp.AskedAgency;
import com.chatbot.licita.domains.biddingresult.pncp.PncpAgencyFinder;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchaseSearch;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.exceptions.InPersonBiddingsUnavailableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.util.function.Supplier;

@Slf4j
@Component
@RequiredArgsConstructor
public class PncpSubagentTools {

    private final PncpAgencyFinder pncpAgencyFinder;
    private final PncpPurchaseSearch pncpPurchaseSearch;
    private final BiddingResultService biddingResultService;
    private final PncpSubagentDescription pncpSubagentDescription;

    @Tool(description = "Procura órgãos no cadastro do PNCP pelo nome. Devolve nome, CNPJ, cidade e estado.")
    public String searchAgencies(
            @ToolParam(description = "Nome do órgão por extenso, sem sigla") String name,
            @ToolParam(required = false, description = "Cidade do órgão, se o pedido informou") String city,
            @ToolParam(required = false, description = "Sigla do estado do órgão, se o pedido informou") String state) {
        AskedAgency asked = new AskedAgency(name, city, state);

        return consult(() -> pncpSubagentDescription.describe(asked, pncpAgencyFinder.find(asked)));
    }

    @Tool(description = "Procura os certames de um órgão com um número. Devolve número, processo, unidade, objeto, se há resultado e o número do PNCP.")
    public String searchBiddings(
            @ToolParam(description = "CNPJ do órgão, como veio de searchAgencies") String cnpj,
            @ToolParam(description = "Pregão, Pregão Eletrônico, Concorrência ou outra modalidade") String modality,
            @ToolParam(description = "Número do certame, sem o ano") String number,
            @ToolParam(description = "Ano do certame, com quatro dígitos") int year) {
        return consult(() -> pncpSubagentDescription.describe(pncpPurchaseSearch.find(cnpj, modality, number, year)));
    }

    @Tool(returnDirect = true, resultConverter = PlainTextConverter.class, description = "Entrega o certame, com os vencedores, itens e preços quando já publicados, e encerra o pedido.")
    public String deliverBidding(
            @ToolParam(description = "Número do PNCP por inteiro, como veio de searchBiddings ou do pedido") String pncpNumber,
            ToolContext toolContext) {
        BiddingOutcome outcome = biddingResultService.outcomeOf(pncpNumber);

        if (outcome.isPublished()) {
            ChatRequestContext.of(toolContext).addPublished(outcome.bidding());
        }

        return pncpSubagentDescription.describe(pncpNumber, outcome);
    }

    @Tool(returnDirect = true, resultConverter = PlainTextConverter.class, description = "Pede o que falta para achar o certame, ou avisa que ele não foi achado, e encerra o pedido.")
    public String askForInformation(@ToolParam(description = "O que foi achado até agora, as opções, se houver, e o que falta saber") String message) {
        return "O certame ainda não foi entregue: " + message;
    }

    private String consult(Supplier<String> consultation) {
        try {
            return consultation.get();
        } catch (InPersonBiddingsUnavailableException exception) {
            log.warn("PNCP did not list the in-person biddings", exception);

            return OutcomeStatus.IN_PERSON_UNAVAILABLE.getDescription();
        } catch (RestClientException exception) {
            log.warn("PNCP did not answer", exception);

            return OutcomeStatus.UNAVAILABLE.getDescription();
        }
    }

}
