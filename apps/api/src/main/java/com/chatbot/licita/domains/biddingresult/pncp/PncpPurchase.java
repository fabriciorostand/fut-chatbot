package com.chatbot.licita.domains.biddingresult.pncp;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public record PncpPurchase(

        @JsonProperty("numeroControlePNCP") String controlNumber,
        @JsonProperty("sequencialCompra") int sequence,
        @JsonProperty("numeroCompra") String number,
        @JsonProperty("anoCompra") int year,
        @JsonProperty("processo") String process,
        @JsonProperty("modalidadeNome") String modality,
        @JsonProperty("objetoCompra") String object,
        @JsonProperty("orgaoEntidade") PncpAgency agency,
        @JsonProperty("unidadeOrgao") PncpUnit unit,
        @JsonProperty("valorTotalHomologado") BigDecimal awardedValue

) {

    public boolean hasResult() {
        return awardedValue != null;
    }

    public String label() {
        return modality + " " + number + "/" + year;
    }

}
