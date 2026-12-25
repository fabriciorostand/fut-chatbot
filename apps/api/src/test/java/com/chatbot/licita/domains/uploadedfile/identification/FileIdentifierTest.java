package com.chatbot.licita.domains.uploadedfile.identification;

import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FileIdentifierTest {

    private final IdentificationModel identificationModel = mock(IdentificationModel.class);

    private final FileIdentifier fileIdentifier = new FileIdentifier(identificationModel);

    @BeforeEach
    void extractsBidding() {
        when(identificationModel.extractBidding(any()))
                .thenReturn(new ExtractedBidding("Prefeitura", "", "Pregão", "5", "2026", "", "Suporte", ""));
    }

    @ParameterizedTest
    @CsvSource({
            "1, 0, NOTICE,",
            "1, 22, NOTICE_WITH_TERMS, 22",
            "0, 1, TERMS_OF_REFERENCE, 1",
            "1, 1, TERMS_OF_REFERENCE, 1"
    })
    void recognizesTypeByWhereDocumentsStart(int noticeStartPage, int termsStartPage, UploadedFileType type, Integer savedTermsPage) {
        when(identificationModel.findDocumentStart(any())).thenReturn(new DocumentStart(noticeStartPage, termsStartPage));

        IdentifiedFile identified = fileIdentifier.identify(List.of("Pregão 5/2026")).orElseThrow();

        assertThat(identified.type()).isEqualTo(type);
        assertThat(identified.termsStartPage()).isEqualTo(savedTermsPage);
    }

    @Test
    void ignoresFileThatIsNotFromBidding() {
        when(identificationModel.findDocumentStart(any())).thenReturn(new DocumentStart(0, 0));

        assertThat(fileIdentifier.identify(List.of("Receita de bolo"))).isEmpty();
        verify(identificationModel, never()).extractBidding(any());
    }

    @Test
    void findsTermsAfterTheFirstPagesAsked() {
        when(identificationModel.findDocumentStart(any())).thenReturn(new DocumentStart(0, 0));
        when(identificationModel.findDocumentStart(startsWith("Página 1:"))).thenReturn(new DocumentStart(1, 0));
        when(identificationModel.findDocumentStart(startsWith("Página 101:"))).thenReturn(new DocumentStart(0, 120));

        IdentifiedFile identified = fileIdentifier.identify(Collections.nCopies(150, "Texto")).orElseThrow();

        assertThat(identified.type()).isEqualTo(UploadedFileType.NOTICE_WITH_TERMS);
        assertThat(identified.termsStartPage()).isEqualTo(120);
    }

    @Test
    void findsEstimatedValueInAnyPage() {
        when(identificationModel.findDocumentStart(any())).thenReturn(new DocumentStart(1, 0));
        when(identificationModel.findEstimatedValue(contains("Página 2: O valor máximo é de R$ 72.571,00")))
                .thenReturn(new EstimatedValue("72571.00"));

        IdentifiedFile identified = fileIdentifier.identify(List.of("Edital", "O valor máximo\né de R$ 72.571,00")).orElseThrow();

        assertThat(identified.bidding().estimatedValue()).isEqualTo(new BigDecimal("72571.00"));
    }

    @Test
    void doesNotAskForValueWhenTextHasNone() {
        when(identificationModel.findDocumentStart(any())).thenReturn(new DocumentStart(1, 0));

        IdentifiedFile identified = fileIdentifier.identify(List.of("Orçamento sigiloso")).orElseThrow();

        assertThat(identified.bidding().estimatedValue()).isNull();
        verify(identificationModel, never()).findEstimatedValue(any());
    }

}
