package com.chatbot.bula.domains.biddingresult.pncp;

import com.chatbot.bula.domains.biddingresult.AskedBidding;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PncpAgencySearchTest {

    private static final String CITY = "27167410000188";
    private static final String WATER = "27834977000160";

    private final PncpApi pncpApi = mock(PncpApi.class);
    private final AgencyChooser agencyChooser = mock(AgencyChooser.class);
    private final PncpAgencySearch search = new PncpAgencySearch(pncpApi, agencyChooser);

    @Test
    void prefersTheAgencyWithTheSameNameEvenOnTheNextPage() {
        when(pncpApi.agenciesNamed("MUNICIPIO DE LINHARES", 1)).thenReturn(Collections.nCopies(10, new PncpAgency("07871399000125", "FACELI DO MUNICIPIO DE LINHARES")));
        when(pncpApi.agenciesNamed("MUNICIPIO DE LINHARES", 2)).thenReturn(List.of(
                new PncpAgency("27167410000340", "MUNICIPIO DE LINHARES"),
                new PncpAgency(CITY, "MUNICIPIO DE LINHARES")
        ));

        assertThat(search.cnpjOf(asked("Município de Linhares"))).contains(CITY);
        verifyNoInteractions(agencyChooser);
    }

    @Test
    void stopsAtTheFirstPageWhenItOnlyHasBranches() {
        when(pncpApi.agenciesNamed("SENADO FEDERAL", 1)).thenReturn(Collections.nCopies(10, new PncpAgency("00530279000115", "SENADO FEDERAL")));

        assertThat(search.cnpjOf(asked("Senado Federal"))).contains("00530279000115");
        verify(pncpApi, never()).agenciesNamed("SENADO FEDERAL", 2);
    }

    @Test
    void letsTheModelChooseWhenTheNameIsNotRegistered() {
        when(pncpApi.agenciesNamed("LINHARES", 1)).thenReturn(List.of(
                new PncpAgency(CITY, "MUNICIPIO DE LINHARES"),
                new PncpAgency(WATER, "SERVICO AUTONOMO DE AGUA E ESGOTO DE LINHARES")
        ));
        when(agencyChooser.choose("Sistema de Água de Linhares ou SAAE de Linhares", List.of("MUNICIPIO DE LINHARES", "SERVICO AUTONOMO DE AGUA E ESGOTO DE LINHARES")))
                .thenReturn(Optional.of("SERVICO AUTONOMO DE AGUA E ESGOTO DE LINHARES"));

        assertThat(search.cnpjOf(asked("Sistema de Água de Linhares", "SAAE de Linhares"))).contains(WATER);
    }

    @Test
    void findsNothingWhenDifferentAgenciesHaveTheSameName() {
        when(pncpApi.agenciesNamed("MUNICIPIO DE BOM JESUS", 1)).thenReturn(List.of(
                new PncpAgency("11111111000111", "MUNICIPIO DE BOM JESUS"),
                new PncpAgency("22222222000122", "MUNICIPIO DE BOM JESUS")
        ));
        when(agencyChooser.choose(any(), any())).thenReturn(Optional.empty());

        assertThat(search.cnpjOf(asked("Município de Bom Jesus"))).isEmpty();
    }

    private AskedBidding asked(String... agencyNames) {
        return new AskedBidding(List.of(agencyNames), "Linhares", "Pregão", "5/2026", "", "Quem ganhou?");
    }

}
