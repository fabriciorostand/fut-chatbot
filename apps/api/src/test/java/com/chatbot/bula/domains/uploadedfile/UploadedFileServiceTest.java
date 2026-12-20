package com.chatbot.bula.domains.uploadedfile;

import com.chatbot.bula.configs.ai.FileExcerptProperties;
import com.chatbot.bula.domains.bidding.BiddingService;
import com.chatbot.bula.domains.uploadedfile.dtos.UploadedFileResponse;
import com.chatbot.bula.domains.uploadedfile.identification.DocumentStart;
import com.chatbot.bula.domains.uploadedfile.identification.ExtractedBidding;
import com.chatbot.bula.domains.uploadedfile.identification.FileIdentifier;
import com.chatbot.bula.domains.uploadedfile.identification.IdentificationModel;
import com.chatbot.bula.evals.EvalDatabase;
import com.chatbot.bula.exceptions.FileIdentificationException;
import com.chatbot.bula.mappers.BiddingMapperImpl;
import com.chatbot.bula.mappers.UploadedFileMapperImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = "ai.file-excerpt.max-characters=20")
@EnableConfigurationProperties(FileExcerptProperties.class)
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        UploadedFileService.class, UploadedFileMapperImpl.class, PdfReader.class, FileIdentifier.class,
        BiddingService.class, BiddingMapperImpl.class
})
class UploadedFileServiceTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private UploadedFileService uploadedFileService;

    @Autowired
    private UploadedFileRepository uploadedFileRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private PdfReader pdfReader;

    @MockitoBean
    private IdentificationModel identificationModel;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeEach
    void identifiesNothingByDefault() {
        when(identificationModel.findDocumentStart(any())).thenReturn(new DocumentStart(0, 0));
    }

    @Test
    void savesTextByPageAndReportsEmptyPages() throws IOException {
        UploadedFileResponse response = uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital", "", "Anexo I"));
        uploadedFileRepository.flush();

        assertThat(response.pageCount()).isEqualTo(3);
        assertThat(response.emptyPages()).containsExactly(2);
        assertThat(jdbcTemplate.queryForList("SELECT content FROM uploaded_file_pages ORDER BY page_number", String.class))
                .containsExactly("Edital", "", "Anexo I");
    }

    @Test
    void reusesFileWithSameContentWithoutReadingItAgain() throws IOException {
        byte[] content = TestPdf.withPages("Edital");

        UploadedFileResponse first = uploadedFileService.upload("edital.pdf", content);
        UploadedFileResponse second = uploadedFileService.upload("copia-do-edital.pdf", content);

        assertThat(second).isEqualTo(first);
        assertThat(uploadedFileRepository.count()).isEqualTo(1);
        verify(pdfReader, times(1)).read(any());
    }

    @Test
    void joinsPagesInExcerptUpToTheLimit() throws IOException {
        UUID notice = uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital 10/2026", "Objeto: suporte")).id();

        assertThat(uploadedFileService.excerptOf(Set.of(notice))).isEqualTo("Arquivo: edital.pdf\nEdital 10/2026\nObjet");
    }

    @Test
    void sharesTheExcerptLimitBetweenFiles() throws IOException {
        UUID notice = uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital 10/2026")).id();
        UUID terms = uploadedFileService.upload("termo.pdf", TestPdf.withPages("Termo de Referência")).id();

        assertThat(uploadedFileService.excerptOf(Set.of(notice, terms)))
                .contains("Arquivo: edital.pdf\nEdital 10/")
                .contains("Arquivo: termo.pdf\nTermo de R")
                .doesNotContain("2026", "Referência");
    }

    @Test
    void groupsNoticeAndTermsOfSameBidding() throws IOException {
        UploadedFileResponse notice = uploadNotice("05");
        UploadedFileResponse terms = uploadTerms("5", "");

        assertThat(notice.type()).isEqualTo(UploadedFileType.NOTICE);
        assertThat(terms.type()).isEqualTo(UploadedFileType.TERMS_OF_REFERENCE);
        assertThat(terms.bidding()).isEqualTo(notice.bidding());
    }

    @Test
    void identifiesFileSavedWithoutType() throws IOException {
        byte[] content = TestPdf.withPages("Edital 5");
        uploadedFileService.upload("edital.pdf", content);
        identifyAs(new DocumentStart(1, 0), "5", "");

        UploadedFileResponse response = uploadedFileService.upload("edital.pdf", content);

        assertThat(response.type()).isEqualTo(UploadedFileType.NOTICE);
        assertThat(response.bidding().number()).isEqualTo("5");
        verify(pdfReader, times(1)).read(any());
    }

    @Test
    void doesNotSaveFileWhenIdentificationFails() throws IOException {
        byte[] content = TestPdf.withPages("Edital");
        when(identificationModel.findDocumentStart(any())).thenThrow(new FileIdentificationException("falhou", null));

        assertThatThrownBy(() -> uploadedFileService.upload("edital.pdf", content))
                .isInstanceOf(FileIdentificationException.class);
        assertThat(uploadedFileRepository.count()).isZero();
    }

    @Test
    void leavesTermsWithoutNumberOrProcessWithoutBidding() throws IOException {
        uploadNotice("5");

        UploadedFileResponse terms = uploadTerms("", "");

        assertThat(terms.type()).isEqualTo(UploadedFileType.TERMS_OF_REFERENCE);
        assertThat(terms.bidding()).isNull();
    }

    private UploadedFileResponse uploadNotice(String number) throws IOException {
        identifyAs(new DocumentStart(1, 0), number, "");

        return uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital " + number));
    }

    private UploadedFileResponse uploadTerms(String number, String processNumber) throws IOException {
        identifyAs(new DocumentStart(0, 1), number, processNumber);

        return uploadedFileService.upload("termo.pdf", TestPdf.withPages("Termo " + number));
    }

    private void identifyAs(DocumentStart start, String number, String processNumber) {
        when(identificationModel.findDocumentStart(any())).thenReturn(start);
        when(identificationModel.extractBidding(any())).thenReturn(new ExtractedBidding(
                "Prefeitura de Linhares", "", "Pregão Eletrônico", number, number.isEmpty() ? "" : "2026", processNumber, "Suporte", ""));
    }

}
