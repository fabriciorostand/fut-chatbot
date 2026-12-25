package com.chatbot.licita.domains.inconsistency;

import com.chatbot.licita.domains.inconsistency.ReadInconsistencies.ReadInconsistency;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import com.chatbot.licita.evals.EvalDatabase;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(InconsistencyService.class)
class InconsistencyServiceTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private InconsistencyService inconsistencyService;

    @Autowired
    private InconsistencyRepository inconsistencyRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private InconsistencyReader inconsistencyReader;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void readsTheInconsistenciesOnceWithBothSides() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        UploadedFileEntity terms = file("tr.pdf", UploadedFileType.TERMS_OF_REFERENCE);
        when(inconsistencyReader.read(anyList())).thenReturn(new ReadInconsistencies(List.of(
                new ReadInconsistency("O TR dispensa a garantia e o edital exige 3%.", "Muda o custo da proposta.",
                        "TR", 35, "11.1. Não haverá exigência da garantia", "edital", 61, "18.1. garantia de 3%"),
                new ReadInconsistency("Item 8.2.4 repete o 8.2.3.", "Não se sabe o que entregar no 8.2.4.",
                        "TR", 33, "8.2.4. Integração com sistemas de terceiros por meio de API", null, null, null)
        )));

        inconsistencyService.inconsistenciesOf(biddingOf(notice, terms));
        List<InconsistencyEntity> inconsistencies = inconsistencyService.inconsistenciesOf(biddingOf(notice, terms));

        assertThat(inconsistencies)
                .extracting(inconsistency -> inconsistency.getUploadedFile().getName(), InconsistencyEntity::getPage,
                        inconsistency -> inconsistency.hasOtherSide() ? inconsistency.getOtherUploadedFile().getName() : null,
                        InconsistencyEntity::getOtherPage)
                .containsExactly(
                        tuple("tr.pdf", 35, "edital.pdf", 61),
                        tuple("tr.pdf", 33, null, null)
                );
        verify(inconsistencyReader, times(1)).read(anyList());
    }

    @Test
    void readsAgainWhenTheBiddingGetsAnUnreadFile() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(inconsistencyReader.read(anyList())).thenReturn(new ReadInconsistencies(List.of(
                new ReadInconsistency("60 (cinquenta) licenças.", "Quantidade incerta.", "edital", 13, "60 (cinquenta)", null, null, null)
        )));
        inconsistencyService.inconsistenciesOf(biddingOf(notice));
        UploadedFileEntity terms = file("tr.pdf", UploadedFileType.TERMS_OF_REFERENCE);
        when(inconsistencyReader.read(anyList())).thenReturn(new ReadInconsistencies(List.of(
                new ReadInconsistency("Edital pede 60 licenças e o TR, 50.", "Quantidade incerta.", "edital", 13, "60", "TR", 33, "50")
        )));

        inconsistencyService.inconsistenciesOf(biddingOf(notice, terms));

        entityManager.flush();
        assertThat(inconsistencyRepository.findAll())
                .extracting(InconsistencyEntity::getDescription)
                .containsExactly("Edital pede 60 licenças e o TR, 50.");
    }

    @Test
    void rejectsInconsistencyOfAFileThatWasNotRead() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(inconsistencyReader.read(anyList())).thenReturn(new ReadInconsistencies(List.of(
                new ReadInconsistency("Garantia divergente.", "Custo incerto.", "edital", 35, "sem garantia", "TR", 61, "3%")
        )));

        assertThatThrownBy(() -> inconsistencyService.inconsistenciesOf(biddingOf(notice)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TR");
    }

    private UploadedFileEntity file(String name, UploadedFileType type) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setName(name);
        file.setContentHash(UUID.randomUUID().toString());
        file.setType(type);
        entityManager.persist(file);

        return file;
    }

    private BiddingFiles biddingOf(UploadedFileEntity... files) {
        List<UUID> fileIds = List.of(files)
                .stream()
                .map(UploadedFileEntity::getId)
                .toList();

        return new BiddingFiles(null, "Pregão 05/2026", "Pregão 05/2026", fileIds);
    }

}
