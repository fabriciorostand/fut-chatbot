package com.chatbot.licita.domains.uploadedfile.identification;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFilePageEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TermsMatcherTest {

    private final IdentificationModel identificationModel = mock(IdentificationModel.class);

    private final TermsMatcher termsMatcher = new TermsMatcher(identificationModel);

    private final UploadedFileEntity terms = file(null, null, "Termo de   referência:\nsuporte técnico");

    private final UploadedFileEntity linhares = file(bidding("SAAE de Linhares", "5", "Plataforma multicanal"), 2, "Edital", "Termo de referência: plataforma");

    private final UploadedFileEntity village = file(bidding("Prefeitura de Vila Fictícia", "90042", "Suporte técnico"), null, "Edital");

    @Test
    void returnsNoticeInThePositionChosenByTheModel() {
        when(identificationModel.findNoticeOfTerms(anyString(), anyString())).thenReturn(new NoticePosition(2));

        assertThat(termsMatcher.noticeOf(terms, List.of(linhares, village))).contains(village);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 3, -1})
    void findsNoNoticeOutsideTheList(int position) {
        when(identificationModel.findNoticeOfTerms(anyString(), anyString())).thenReturn(new NoticePosition(position));

        assertThat(termsMatcher.noticeOf(terms, List.of(linhares, village))).isEmpty();
    }

    @Test
    void describesNoticesWithTheBeginningOfTheirEmbeddedTerms() {
        when(identificationModel.findNoticeOfTerms(anyString(), anyString())).thenReturn(new NoticePosition(0));

        termsMatcher.noticeOf(terms, List.of(linhares, village));

        verify(identificationModel).findNoticeOfTerms(eq("Termo de referência: suporte técnico"), eq("""
                Posição 1: Pregão Eletrônico 5/2026 de SAAE de Linhares. Objeto: Plataforma multicanal
                Termo de referência que acompanha o edital, início: Termo de referência: plataforma

                Posição 2: Pregão Eletrônico 90042/2026 de Prefeitura de Vila Fictícia. Objeto: Suporte técnico"""));
    }

    @Test
    void identifiesBiddingByProcessWhenItHasNoNumber() {
        BiddingEntity bidding = bidding("SAAE de Linhares", null, "Plataforma multicanal");
        bidding.setProcessNumber("1361/2025");
        when(identificationModel.findNoticeOfTerms(anyString(), any())).thenReturn(new NoticePosition(0));

        termsMatcher.noticeOf(terms, List.of(file(bidding, null, "Edital")));

        verify(identificationModel).findNoticeOfTerms(anyString(), eq("Posição 1: Processo 1361/2025 de SAAE de Linhares. Objeto: Plataforma multicanal"));
    }

    private BiddingEntity bidding(String agencyName, String number, String object) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setAgencyName(agencyName);
        bidding.setModality("Pregão Eletrônico");
        bidding.setNumber(number);
        bidding.setYear(2026);
        bidding.setObject(object);

        return bidding;
    }

    private UploadedFileEntity file(BiddingEntity bidding, Integer termsStartPage, String... pages) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setBidding(bidding);
        file.setTermsStartPage(termsStartPage);

        for (int number = 1; number <= pages.length; number++) {
            UploadedFilePageEntity page = new UploadedFilePageEntity();
            page.setPageNumber(number);
            page.setContent(pages[number - 1]);
            file.getPages().add(page);
        }

        return file;
    }

}
