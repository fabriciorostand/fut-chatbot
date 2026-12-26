package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.exceptions.InPersonBiddingsUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.web.client.ResourceAccessException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PncpPurchaseSearchTest {

    private static final String CNPJ = "27834977000160";
    private static final PncpPurchase PURCHASE = new PncpPurchase("control", 24, "000005", 2026, "001361/2025",
            "Pregão - Eletrônico", "Mensageria", new PncpAgency(CNPJ, "SAAE"), new PncpUnit("SEDE", "ES"), null);

    private final PncpApi pncpApi = mock(PncpApi.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-04-20T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final PncpPurchaseSearch search = new PncpPurchaseSearch(pncpApi, new PncpAgencySearch(pncpApi), new PncpPurchaseMatcher(), clock);

    @BeforeEach
    void listsTheModalities() {
        when(pncpApi.modalities()).thenReturn(List.of(
                new PncpModality(6, "Pregão - Eletrônico"),
                new PncpModality(7, "Pregão - Presencial"),
                new PncpModality(18, "Pregão – Eletrônico Internacional ")
        ));
        when(pncpApi.purchasesOf(anyString(), anyInt(), any(), any(), anyInt(), anyInt())).thenReturn(Optional.empty());
    }

    @Test
    void searchesEveryPageAroundTheSession() {
        LocalDate start = LocalDate.of(2026, 2, 8);
        LocalDate today = LocalDate.of(2026, 4, 20);
        when(pncpApi.purchasesOf(CNPJ, 6, start, today, 1, 50)).thenReturn(Optional.of(new PncpPurchasePage(List.of(), 1)));
        when(pncpApi.purchasesOf(CNPJ, 6, start, today, 2, 50)).thenReturn(Optional.of(new PncpPurchasePage(List.of(PURCHASE), 0)));

        assertThat(search.find(bidding(CNPJ))).containsExactly(PURCHASE);
        verify(pncpApi, never()).purchasesOf(anyString(), eq(18), any(), any(), anyInt(), anyInt());
    }

    @Test
    void searchesOlderPublicationsWhenTheSessionWasPostponed() {
        when(pncpApi.purchasesOf(CNPJ, 6, LocalDate.of(2025, 4, 9), LocalDate.of(2026, 2, 7), 1, 50))
                .thenReturn(Optional.of(new PncpPurchasePage(List.of(PURCHASE), 0)));

        assertThat(search.find(bidding(CNPJ))).containsExactly(PURCHASE);
    }

    @Test
    void findsTheHeadOfficeByTheNameWhenTheNoticeHasNoCnpj() {
        when(pncpApi.agenciesNamed("SERVICO AUTONOMO DE AGUA E ESGOTO DE LINHARES", 1))
                .thenReturn(List.of(new PncpAgency("27834977000240", "SAAE"), new PncpAgency(CNPJ, "SAAE")));
        when(pncpApi.purchasesOf(CNPJ, 6, LocalDate.of(2026, 2, 8), LocalDate.of(2026, 4, 20), 1, 50))
                .thenReturn(Optional.of(new PncpPurchasePage(List.of(PURCHASE), 0)));

        assertThat(search.find(bidding(null))).containsExactly(PURCHASE);
    }

    @Test
    void findsNothingWhenTheNameBelongsToMoreThanOneAgency() {
        when(pncpApi.agenciesNamed(anyString(), eq(1)))
                .thenReturn(List.of(new PncpAgency("11111111000111", "SAAE"), new PncpAgency(CNPJ, "SAAE")));

        assertThat(search.find(bidding(null))).isEmpty();
        verify(pncpApi, never()).purchasesOf(anyString(), anyInt(), any(), any(), anyInt(), anyInt());
    }

    @Test
    void searchesTheAskedNumberInEveryQuarterOfItsYear() {
        when(pncpApi.purchasesOf(CNPJ, 6, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30), 1, 50))
                .thenReturn(Optional.of(new PncpPurchasePage(List.of(PURCHASE), 0)));

        assertThat(search.find(CNPJ, "Pregão", "5", 2026)).containsExactly(PURCHASE);
        verify(pncpApi, never()).purchasesOf(anyString(), eq(7), any(), any(), anyInt(), anyInt());
        verify(pncpApi, never()).purchasesOf(anyString(), anyInt(), eq(LocalDate.of(2026, 7, 1)), any(), anyInt(), anyInt());
    }

    @Test
    void searchesTheWholeYearBecauseANumberCanRepeatInAnotherQuarter() {
        PncpPurchase repeated = new PncpPurchase("other", 9, "000005", 2026, "000122/2026", "Pregão - Eletrônico", "Limpeza",
                new PncpAgency(CNPJ, "SAAE"), new PncpUnit("SAUDE", "ES"), null);
        when(pncpApi.purchasesOf(CNPJ, 6, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), 1, 50))
                .thenReturn(Optional.of(new PncpPurchasePage(List.of(repeated), 0)));
        when(pncpApi.purchasesOf(CNPJ, 6, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30), 1, 50))
                .thenReturn(Optional.of(new PncpPurchasePage(List.of(PURCHASE), 0)));

        assertThat(search.find(CNPJ, "Pregão", "5", 2026)).containsExactly(repeated, PURCHASE);
        assertThat(search.find(CNPJ, "Pregão", "500", 2026)).isEmpty();
    }

    @Test
    void searchesTheInPersonBiddingsMonthByMonth() {
        when(pncpApi.purchasesOf(CNPJ, 7, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28), 1, 50))
                .thenReturn(Optional.of(new PncpPurchasePage(List.of(PURCHASE), 0)));

        assertThat(search.find(CNPJ, "Pregão Presencial", "5", 2026)).containsExactly(PURCHASE);
        verify(pncpApi, times(4)).purchasesOf(eq(CNPJ), eq(7), any(), any(), eq(1), eq(50));
        verify(pncpApi, never()).purchasesOf(anyString(), eq(6), any(), any(), anyInt(), anyInt());
    }

    @Test
    void searchesTheInPersonBiddingOfAnUploadedNoticeMonthByMonth() {
        BiddingEntity bidding = bidding(CNPJ);
        bidding.setModality("Pregão Presencial");
        when(pncpApi.purchasesOf(CNPJ, 7, LocalDate.of(2026, 4, 8), LocalDate.of(2026, 4, 20), 1, 50))
                .thenReturn(Optional.of(new PncpPurchasePage(List.of(PURCHASE), 0)));

        assertThat(search.find(bidding)).containsExactly(PURCHASE);
        verify(pncpApi).purchasesOf(CNPJ, 7, LocalDate.of(2026, 2, 8), LocalDate.of(2026, 3, 7), 1, 50);
    }

    @Test
    void looksForTheInPersonBiddingsOnlyAfterAllTheOthers() {
        search.find(CNPJ, "Pregão", "500", 2026);

        InOrder order = inOrder(pncpApi);
        order.verify(pncpApi, times(2)).purchasesOf(anyString(), eq(6), any(), any(), anyInt(), anyInt());
        order.verify(pncpApi, times(2)).purchasesOf(anyString(), eq(18), any(), any(), anyInt(), anyInt());
        order.verify(pncpApi, times(4)).purchasesOf(anyString(), eq(7), any(), any(), anyInt(), anyInt());
    }

    @Test
    void tellsWhenOnlyTheInPersonBiddingsCouldNotBeListed() {
        when(pncpApi.purchasesOf(anyString(), eq(7), any(), any(), anyInt(), anyInt())).thenThrow(new ResourceAccessException("timeout"));

        assertThatThrownBy(() -> search.find(CNPJ, "Pregão", "500", 2026)).isInstanceOf(InPersonBiddingsUnavailableException.class);
        assertThatThrownBy(() -> search.find(CNPJ, "Pregão Presencial", "500", 2026)).isInstanceOf(ResourceAccessException.class);
    }

    @Test
    void doesNotSendAllTheMonthsToThePortalAtOnce() {
        AtomicInteger running = new AtomicInteger();
        AtomicInteger mostAtOnce = new AtomicInteger();
        when(pncpApi.purchasesOf(anyString(), eq(7), any(), any(), anyInt(), anyInt())).thenAnswer(invocation -> {
            mostAtOnce.accumulateAndGet(running.incrementAndGet(), Math::max);
            Thread.sleep(50);
            running.decrementAndGet();

            return Optional.empty();
        });

        search.find(CNPJ, "Pregão Presencial", "5", 2025);

        assertThat(mostAtOnce.get()).isBetween(2, 4);
        verify(pncpApi, times(12)).purchasesOf(anyString(), eq(7), any(), any(), anyInt(), anyInt());
    }

    private BiddingEntity bidding(String cnpj) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setAgencyName("Serviço Autônomo de Água e Esgoto de Linhares-ES");
        bidding.setAgencyCnpj(cnpj);
        bidding.setModality("Pregão Eletrônico");
        bidding.setNumber("5");
        bidding.setYear(2026);
        bidding.setProcessNumber("001361/2025");
        bidding.setSessionAt(Instant.parse("2026-04-09T11:00:00Z"));

        return bidding;
    }

}
