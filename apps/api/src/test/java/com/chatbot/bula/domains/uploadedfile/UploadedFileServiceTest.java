package com.chatbot.bula.domains.uploadedfile;

import com.chatbot.bula.domains.uploadedfile.dtos.UploadedFileResponse;
import com.chatbot.bula.evals.EvalDatabase;
import com.chatbot.bula.mappers.UploadedFileMapperImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({UploadedFileService.class, UploadedFileMapperImpl.class, PdfReader.class})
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

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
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

}
