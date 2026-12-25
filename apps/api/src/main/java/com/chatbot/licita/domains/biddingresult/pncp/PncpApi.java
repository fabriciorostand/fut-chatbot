package com.chatbot.licita.domains.biddingresult.pncp;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PncpApi {

    @GetExchange("/pncp/v1/orgaos/")
    List<PncpAgency> agenciesNamed(@RequestParam("razaoSocial") String name, @RequestParam("pagina") int page);

    @GetExchange("/pncp/v1/modalidades")
    List<PncpModality> modalities();

    @GetExchange("/consulta/v1/contratacoes/publicacao")
    Optional<PncpPurchasePage> purchasesOf(@RequestParam("cnpj") String cnpj,
                                           @RequestParam("codigoModalidadeContratacao") int modality,
                                           @RequestParam("dataInicial") @DateTimeFormat(pattern = "yyyyMMdd") LocalDate start,
                                           @RequestParam("dataFinal") @DateTimeFormat(pattern = "yyyyMMdd") LocalDate end,
                                           @RequestParam("pagina") int page,
                                           @RequestParam("tamanhoPagina") int size);

    @GetExchange("/consulta/v1/orgaos/{cnpj}/compras/{year}/{sequence}")
    PncpPurchase purchaseOf(@PathVariable String cnpj, @PathVariable int year, @PathVariable int sequence);

    @GetExchange("/pncp/v1/orgaos/{cnpj}/compras/{year}/{sequence}/itens")
    List<PncpItem> itemsOf(@PathVariable String cnpj,
                           @PathVariable int year,
                           @PathVariable int sequence,
                           @RequestParam("pagina") int page,
                           @RequestParam("tamanhoPagina") int size);

    @GetExchange("/pncp/v1/orgaos/{cnpj}/compras/{year}/{sequence}/itens/{item}/resultados")
    List<PncpItemResult> resultsOf(@PathVariable String cnpj,
                                   @PathVariable int year,
                                   @PathVariable int sequence,
                                   @PathVariable int item);

}
