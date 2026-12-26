package com.chatbot.licita.domains.biddingresult.pncp;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PncpAgencySearchTest {

    private static final String CITY = "27167410000188";

    private final PncpApi pncpApi = mock(PncpApi.class);
    private final PncpAgencySearch search = new PncpAgencySearch(pncpApi);

    @Test
    void prefersTheAgencyWithTheSameNameEvenOnTheNextPage() {
        when(pncpApi.agenciesNamed("MUNICIPIO DE LINHARES", 1)).thenReturn(Collections.nCopies(10, new PncpAgency("07871399000125", "FACELI DO MUNICIPIO DE LINHARES")));
        when(pncpApi.agenciesNamed("MUNICIPIO DE LINHARES", 2)).thenReturn(List.of(
                new PncpAgency("27167410000340", "MUNICIPIO DE LINHARES"),
                new PncpAgency(CITY, "MUNICIPIO DE LINHARES")
        ));

        assertThat(search.cnpjOf("Município de Linhares")).contains(CITY);
    }

    @Test
    void stopsAtTheFirstPageWhenItOnlyHasBranches() {
        when(pncpApi.agenciesNamed("SENADO FEDERAL", 1)).thenReturn(Collections.nCopies(10, new PncpAgency("00530279000115", "SENADO FEDERAL")));

        assertThat(search.cnpjOf("Senado Federal")).contains("00530279000115");
        verify(pncpApi, never()).agenciesNamed("SENADO FEDERAL", 2);
    }

    @Test
    void searchesWithoutTheOrdinalIndicatorThatThePortalDoesNotUse() {
        when(pncpApi.agenciesNamed("TRIBUNAL REGIONAL FEDERAL DA 4 REGIAO", 1)).thenReturn(List.of(
                new PncpAgency("92518737000119", "TRIBUNAL REGIONAL FEDERAL DA 4 REGIAO"),
                new PncpAgency("92518737000208", "TRIBUNAL REGIONAL FEDERAL DA 4 REGIAO")
        ));

        assertThat(search.cnpjOf("Tribunal Regional Federal da 4ª Região")).contains("92518737000119");
    }

    @Test
    void findsNothingWhenDifferentAgenciesHaveTheSameName() {
        when(pncpApi.agenciesNamed("MUNICIPIO DE BOM JESUS", 1)).thenReturn(List.of(
                new PncpAgency("11111111000111", "MUNICIPIO DE BOM JESUS"),
                new PncpAgency("22222222000122", "MUNICIPIO DE BOM JESUS")
        ));

        assertThat(search.cnpjOf("Município de Bom Jesus")).isEmpty();
    }

}
