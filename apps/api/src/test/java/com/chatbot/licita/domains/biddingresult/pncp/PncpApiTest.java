package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.configs.pncp.PncpConfig;
import com.chatbot.licita.configs.pncp.PncpProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PncpApiTest {

    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private PncpApi pncpApi;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.start();
        pncpApi = new PncpConfig().pncpApi(new PncpProperties("http://localhost:" + server.getAddress().getPort() + "/api", Duration.ofSeconds(5)));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void readsThePublishedPurchases() {
        answer("""
                {"data": [{"numeroControlePNCP": "27834977000160-1-000024/2026", "sequencialCompra": 24, "numeroCompra": "000005",
                "anoCompra": 2026, "processo": "001361/2025", "modalidadeNome": "Pregão - Eletrônico", "objetoCompra": "Mensageria",
                "orgaoEntidade": {"cnpj": "27834977000160", "razaoSocial": "SAAE", "esferaId": "M"},
                "unidadeOrgao": {"nomeUnidade": "SEDE", "ufSigla": "ES"}, "valorTotalHomologado": 49680.5}],
                "totalPaginas": 1, "paginasRestantes": 0}
                """);

        assertThat(pncpApi.purchasesOf("27834977000160", 6, LocalDate.of(2026, 2, 8), LocalDate.of(2026, 4, 20), 1, 50)).contains(
                new PncpPurchasePage(List.of(new PncpPurchase("27834977000160-1-000024/2026", 24, "000005", 2026, "001361/2025",
                        "Pregão - Eletrônico", "Mensageria", new PncpAgency("27834977000160", "SAAE"), new PncpUnit("SEDE", "ES"), new BigDecimal("49680.5"))), 0));
        assertThat(requests).containsExactly("/api/consulta/v1/contratacoes/publicacao?cnpj=27834977000160&codigoModalidadeContratacao=6"
                + "&dataInicial=20260208&dataFinal=20260420&pagina=1&tamanhoPagina=50");
    }

    @Test
    void readsTheCityOfEachUnit() {
        answer("""
                [{"codigoUnidade": "1", "nomeUnidade": "SEDE", "municipio": {"nome": "Viana", "codigoIbge": "3205101",
                "uf": {"siglaUF": "ES", "nomeUF": "Espírito Santo"}}}]
                """);

        assertThat(pncpApi.unitsOf("27165547000101")).containsExactly(new PncpAgencyUnit(new PncpCity("Viana", new PncpState("ES"))));
        assertThat(requests).containsExactly("/api/pncp/v1/orgaos/27165547000101/unidades");
    }

    @Test
    void readsNoPurchasesFromAnEmptyAnswer() {
        answer("");

        assertThat(pncpApi.purchasesOf("27834977000160", 6, LocalDate.of(2026, 2, 8), LocalDate.of(2026, 4, 20), 1, 50)).isEmpty();
    }

    @Test
    void readsTheResultOfAnItem() {
        answer("""
                [{"niFornecedor": "03063803000183", "nomeRazaoSocialFornecedor": "MONITCALL", "quantidadeHomologada": 12.0,
                "valorUnitarioHomologado": 3890.0, "valorTotalHomologado": 46680.0, "dataResultado": "2026-08-10",
                "dataCancelamento": null, "ordemClassificacaoSrp": 1}]
                """);

        assertThat(pncpApi.resultsOf("27834977000160", 2026, 24, 4)).containsExactly(new PncpItemResult("03063803000183", "MONITCALL",
                new BigDecimal("12.0"), new BigDecimal("3890.0"), new BigDecimal("46680.0"), LocalDate.of(2026, 8, 10), null, 1));
        assertThat(requests).containsExactly("/api/pncp/v1/orgaos/27834977000160/compras/2026/24/itens/4/resultados");
    }

    private void answer(String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);

        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestURI().toString());
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(body.length == 0 ? 204 : 200, body.length == 0 ? -1 : body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }

}
