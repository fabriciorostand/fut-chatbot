package com.chatbot.licita.domains.biddingresult;

import com.chatbot.licita.domains.biddingresult.pncp.PncpAgency;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;
import com.chatbot.licita.domains.biddingresult.pncp.PncpUnit;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BiddingOutcomeDescriptionTest {

    private final BiddingOutcomeDescription description = new BiddingOutcomeDescription();

    @Test
    void addsUpThePricesOfEachWinner() {
        BiddingOutcome outcome = BiddingOutcome.published(List.of(
                result(1, "Instalação", "MONITCALL", "03063803000183", "1", "3000.50"),
                result(2, "Treinamento", "OUTRA", "41741587000177", "1", "1500"),
                result(3, "Licenças", "MONITCALL", "03063803000183", "12", "3890")
        ));

        assertThat(description.describe(outcome)).isEqualTo("""
                O resultado está publicado no PNCP.

                Total de todos os vencedores: R$ 51.180,50

                Vencedores:
                - MONITCALL (CNPJ 03.063.803/0001-83): total R$ 49.680,50, itens 1, 3, resultado de 10/08/2026
                - OUTRA (CNPJ 41.741.587/0001-77): total R$ 1.500,00, itens 2, resultado de 10/08/2026

                Itens:
                - Item 1, Instalação: vencedor MONITCALL, quantidade 1, valor unitário R$ 3.000,50, total R$ 3.000,50
                - Item 2, Treinamento: vencedor OUTRA, quantidade 1, valor unitário R$ 1.500,00, total R$ 1.500,00
                - Item 3, Licenças: vencedor MONITCALL, quantidade 12, valor unitário R$ 3.890,00, total R$ 46.680,00""");
    }

    @Test
    void explainsWhyThereIsNoResult() {
        assertThat(description.describe(BiddingOutcome.without(OutcomeStatus.WITHOUT_WINNER)))
                .isEqualTo("O certame está no PNCP, mas ainda não há vencedor publicado.");
    }

    @Test
    void listsTheBiddingsWithTheSameNumber() {
        PncpPurchase option = new PncpPurchase("29979036000140-1-000044/2025", 44, "90001", 2025, "35014.1/2025", "Pregão - Eletrônico", "Limpeza",
                new PncpAgency("29979036000140", "INSS"), new PncpUnit("SUPERINTENDENCIA SUL", "SC"));

        assertThat(description.describe(BiddingOutcome.several(List.of(option))))
                .endsWith("Certames encontrados:\n- Pregão - Eletrônico 90001/2025, unidade SUPERINTENDENCIA SUL (SC), PNCP 29979036000140-1-000044/2025: Limpeza");
    }

    private BiddingResultEntity result(int item, String itemDescription, String winner, String document, String quantity, String unitPrice) {
        BiddingResultEntity result = new BiddingResultEntity();
        result.setItemNumber(item);
        result.setItemDescription(itemDescription);
        result.setWinnerName(winner);
        result.setWinnerDocument(document);
        result.setQuantity(new BigDecimal(quantity));
        result.setUnitPrice(new BigDecimal(unitPrice));
        result.setTotalPrice(new BigDecimal(quantity).multiply(new BigDecimal(unitPrice)));
        result.setResultDate(LocalDate.of(2026, 8, 10));

        return result;
    }

}
