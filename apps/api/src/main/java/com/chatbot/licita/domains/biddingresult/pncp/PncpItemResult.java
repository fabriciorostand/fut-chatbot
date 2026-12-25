package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PncpItemResult(

        @JsonProperty("niFornecedor") String supplierDocument,
        @JsonProperty("nomeRazaoSocialFornecedor") String supplierName,
        @JsonProperty("quantidadeHomologada") BigDecimal quantity,
        @JsonProperty("valorUnitarioHomologado") BigDecimal unitPrice,
        @JsonProperty("valorTotalHomologado") BigDecimal totalPrice,
        @JsonProperty("dataResultado") LocalDate date,
        @JsonProperty("dataCancelamento") String canceledAt,
        @JsonProperty("ordemClassificacaoSrp") Integer rank

) {

    public boolean isWinner() {
        return canceledAt == null && (rank == null || rank == 1);
    }

}
