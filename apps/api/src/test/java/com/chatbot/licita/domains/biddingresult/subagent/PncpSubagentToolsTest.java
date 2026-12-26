package com.chatbot.licita.domains.biddingresult.subagent;

import com.chatbot.licita.domains.assistant.tools.AssistantTool;
import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.biddingresult.BiddingOutcome;
import com.chatbot.licita.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.licita.domains.biddingresult.BiddingResultEntity;
import com.chatbot.licita.domains.biddingresult.BiddingResultService;
import com.chatbot.licita.domains.biddingresult.OutcomeStatus;
import com.chatbot.licita.domains.biddingresult.pncp.AskedAgency;
import com.chatbot.licita.domains.biddingresult.pncp.FoundAgencies;
import com.chatbot.licita.domains.biddingresult.pncp.LocatedAgency;
import com.chatbot.licita.domains.biddingresult.pncp.PncpAgency;
import com.chatbot.licita.domains.biddingresult.pncp.PncpAgencyFinder;
import com.chatbot.licita.domains.biddingresult.pncp.PncpCity;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchaseSearch;
import com.chatbot.licita.domains.biddingresult.pncp.PncpState;
import com.chatbot.licita.domains.biddingresult.pncp.PncpUnit;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.exceptions.InPersonBiddingsUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PncpSubagentToolsTest {

    private static final String PNCP_NUMBER = "27165547000101-1-000003/2025";
    private static final PncpAgency VIANA = new PncpAgency("27165547000101", "MUNICIPIO DE VIANA");
    private static final PncpAgency FUND = new PncpAgency("14144296000129", "FUNDO DE ASSISTENCIA SOCIAL DO MUNICIPIO DE VIANA");
    private static final PncpPurchase PURCHASE = new PncpPurchase(PNCP_NUMBER, 3, "000007", 2025, "025233/2024", "Pregão - Eletrônico",
            "Iluminação pública", VIANA, new PncpUnit("Prefeitura Municipal de Viana", "ES"), new BigDecimal("2738893.69"));

    private final PncpAgencyFinder pncpAgencyFinder = mock(PncpAgencyFinder.class);
    private final PncpPurchaseSearch pncpPurchaseSearch = mock(PncpPurchaseSearch.class);
    private final BiddingResultService biddingResultService = mock(BiddingResultService.class);
    private final PncpSubagentTools tools = new PncpSubagentTools(pncpAgencyFinder, pncpPurchaseSearch, biddingResultService,
            new PncpSubagentDescription(pncpAgencyFinder, new BiddingOutcomeDescription()));
    private final ChatRequestContext chatRequest = new ChatRequestContext("pergunta");
    private final ToolContext toolContext = new ToolContext(chatRequest.toToolContext());

    @Test
    void offersOnlyToTheSubagentTheToolsThatSearchAndTheOnesThatFinish() {
        assertThat(tools).isNotInstanceOf(AssistantTool.class);
        assertThat(ToolCallbacks.from(tools))
                .extracting(tool -> tool.getToolDefinition().name() + " " + tool.getToolMetadata().returnDirect())
                .containsExactlyInAnyOrder("searchAgencies false", "searchBiddings false", "deliverBidding true", "askForInformation true");
    }

    @Test
    void listsTheAgenciesWithTheirCities() {
        when(pncpAgencyFinder.find(new AskedAgency("Município de Viana", "", "ES"))).thenReturn(new FoundAgencies(
                List.of(located(VIANA, "ES")), List.of(new LocatedAgency(FUND, List.of())), true));

        assertThat(call("searchAgencies", "{\"name\": \"Município de Viana\", \"state\": \"ES\"}")).contains(
                "Órgãos com esse nome:", "- MUNICIPIO DE VIANA, CNPJ 27165547000101, Viana/ES",
                "Outros órgãos, com nome parecido:", "- FUNDO DE ASSISTENCIA SOCIAL DO MUNICIPIO DE VIANA, CNPJ 14144296000129, cidade não localizada",
                "Há mais órgãos com nome parecido").doesNotContain("Nenhum órgão");
    }

    @Test
    void warnsWhenTheAgencyIsNotInTheAskedState() {
        when(pncpAgencyFinder.find(any())).thenReturn(new FoundAgencies(List.of(located(VIANA, "ES")), List.of(), false));

        assertThat(tools.searchAgencies("Município de Viana", "Viana", "PR"))
                .startsWith("Nenhum órgão com esse nome foi confirmado em PR.")
                .contains("Viana/ES");
    }

    @Test
    void tellsWhenNoAgencyHasTheName() {
        when(pncpAgencyFinder.find(any())).thenReturn(new FoundAgencies(List.of(), List.of(), false));

        assertThat(tools.searchAgencies("SEMAE", null, null)).startsWith("Nenhum órgão com esse nome no cadastro.");
    }

    @Test
    void listsTheBiddingsWithTheirPncpNumbers() {
        when(pncpPurchaseSearch.find(VIANA.cnpj(), "Pregão", "7", 2025)).thenReturn(List.of(PURCHASE));

        assertThat(call("searchBiddings", "{\"cnpj\": \"27165547000101\", \"modality\": \"Pregão\", \"number\": \"7\", \"year\": 2025}"))
                .contains("- Pregão - Eletrônico 000007/2025, processo 025233/2024, unidade Prefeitura Municipal de Viana, com resultado, PNCP "
                        + PNCP_NUMBER + ": Iluminação pública");
        assertThat(tools.searchBiddings(VIANA.cnpj(), "Pregão", "500", 2025)).startsWith("Nenhum certame");
    }

    @Test
    void tellsWhenThePortalDoesNotAnswer() {
        when(pncpAgencyFinder.find(any())).thenThrow(new ResourceAccessException("timeout"));
        when(pncpPurchaseSearch.find(VIANA.cnpj(), "Pregão", "7", 2025)).thenThrow(new ResourceAccessException("timeout"));

        assertThat(tools.searchAgencies("Município de Viana", null, null)).isEqualTo(OutcomeStatus.UNAVAILABLE.getDescription());
        assertThat(tools.searchBiddings(VIANA.cnpj(), "Pregão", "7", 2025)).isEqualTo(OutcomeStatus.UNAVAILABLE.getDescription());
    }

    @Test
    void tellsWhenOnlyTheInPersonBiddingsCouldNotBeListed() {
        when(pncpPurchaseSearch.find(VIANA.cnpj(), "Pregão", "7", 2025))
                .thenThrow(new InPersonBiddingsUnavailableException(new ResourceAccessException("timeout")));

        assertThat(tools.searchBiddings(VIANA.cnpj(), "Pregão", "7", 2025)).isEqualTo(OutcomeStatus.IN_PERSON_UNAVAILABLE.getDescription());
    }

    @Test
    void deliversTheWinnersWithTheConsultedAgency() {
        when(biddingResultService.outcomeOf(PNCP_NUMBER)).thenReturn(BiddingOutcome.published(List.of(result())));
        when(pncpAgencyFinder.locate(VIANA)).thenReturn(located(VIANA, "ES"));

        assertThat(tools.deliverBidding(PNCP_NUMBER, toolContext))
                .startsWith("Órgão consultado: MUNICIPIO DE VIANA, CNPJ 27165547000101, Viana/ES\n"
                        + "Certame: Pregão Eletrônico 7/2025 - MUNICIPIO DE VIANA - Iluminação pública, PNCP " + PNCP_NUMBER)
                .contains("ILUMITERRA", "Total de todos os vencedores: R$ 2.738.893,69");
        assertThat(chatRequest.getBiddings()).extracting(BiddingEntity::getNumber).containsExactly("7");
        assertThat(chatRequest.getPncpNumbers()).containsExactly(PNCP_NUMBER);
    }

    @Test
    void deliversABiddingWithoutWinnerWithTheConsultedAgency() {
        when(biddingResultService.outcomeOf(PNCP_NUMBER)).thenReturn(BiddingOutcome.withoutWinner(List.of(PURCHASE)));
        when(pncpAgencyFinder.locate(VIANA)).thenReturn(located(VIANA, "ES"));

        assertThat(tools.deliverBidding(PNCP_NUMBER, toolContext))
                .startsWith("Órgão consultado: MUNICIPIO DE VIANA, CNPJ 27165547000101, Viana/ES")
                .endsWith(OutcomeStatus.WITHOUT_WINNER.getDescription());
        assertThat(chatRequest.getBiddings()).isEmpty();
        assertThat(chatRequest.getPncpNumbers()).isEmpty();
    }

    @Test
    void deliversTheReasonWhenTheBiddingCannotBeRead() {
        when(biddingResultService.outcomeOf(PNCP_NUMBER)).thenReturn(BiddingOutcome.without(OutcomeStatus.UNAVAILABLE));

        assertThat(tools.deliverBidding(PNCP_NUMBER, toolContext)).isEqualTo("Certame: PNCP " + PNCP_NUMBER + "\n\n" + OutcomeStatus.UNAVAILABLE.getDescription());
    }

    @Test
    void asksForWhatIsMissing() {
        assertThat(tools.askForInformation("De qual estado é a prefeitura?"))
                .isEqualTo("O certame ainda não foi entregue: De qual estado é a prefeitura?");
    }

    private String call(String name, String arguments) {
        return Arrays.stream(ToolCallbacks.from(tools))
                .filter(tool -> tool.getToolDefinition().name().equals(name))
                .map(tool -> tool.call(arguments))
                .findFirst()
                .orElseThrow();
    }

    private LocatedAgency located(PncpAgency agency, String state) {
        return new LocatedAgency(agency, List.of(new PncpCity("Viana", new PncpState(state))));
    }

    private BiddingResultEntity result() {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setAgencyName(VIANA.name());
        bidding.setAgencyCnpj(VIANA.cnpj());
        bidding.setModality("Pregão Eletrônico");
        bidding.setNumber("7");
        bidding.setYear(2025);
        bidding.setObject("Iluminação pública");
        bidding.setPncpNumber(PNCP_NUMBER);

        BiddingResultEntity result = new BiddingResultEntity();
        result.setBidding(bidding);
        result.setItemNumber(1);
        result.setItemDescription("Manutenção");
        result.setWinnerName("ILUMITERRA");
        result.setWinnerDocument("03063803000183");
        result.setQuantity(BigDecimal.ONE);
        result.setUnitPrice(new BigDecimal("2738893.69"));
        result.setTotalPrice(new BigDecimal("2738893.69"));
        result.setResultDate(LocalDate.of(2025, 5, 10));

        return result;
    }

}
