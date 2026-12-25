package com.chatbot.licita.domains.requirement;

import com.chatbot.licita.domains.requirement.ReadRequirements.ReadRequirement;
import com.chatbot.licita.domains.requirement.ReadRequirements.ReadTeamRole;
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
@Import(RequirementService.class)
class RequirementServiceTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private RequirementService requirementService;

    @Autowired
    private RequirementRepository requirementRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private RequirementReader requirementReader;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void readsTheFilesOnceAndKeepsTheReadingOrder() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        UploadedFileEntity terms = file("tr.pdf", UploadedFileType.TERMS_OF_REFERENCE);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(
                new ReadRequirement("edital", RequirementCategory.TAX_AND_LABOR, "Regularidade com o FGTS.", 11),
                new ReadRequirement("TR", RequirementCategory.TECHNICAL, "Atestado de 60 licenças.", 33),
                new ReadRequirement("edital", RequirementCategory.DECLARATIONS, "Declaração de que não emprega menor.", 3)
        ), List.of()));

        requirementService.requirementsOf(biddingOf(notice, terms));
        List<RequirementEntity> requirements = requirementService.requirementsOf(biddingOf(notice, terms));

        assertThat(requirements)
                .extracting(requirement -> requirement.getUploadedFile().getName(), RequirementEntity::getDescription, RequirementEntity::getPage)
                .containsExactly(
                        tuple("edital.pdf", "Regularidade com o FGTS.", 11),
                        tuple("tr.pdf", "Atestado de 60 licenças.", 33),
                        tuple("edital.pdf", "Declaração de que não emprega menor.", 3)
                );
        verify(requirementReader, times(1)).read(anyList());
    }

    @Test
    void readsAgainWhenTheBiddingGetsAnUnreadFile() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(
                new ReadRequirement("edital", RequirementCategory.TAX_AND_LABOR, "Regularidade com o FGTS.", 11)
        ), List.of()));
        requirementService.requirementsOf(biddingOf(notice));
        UploadedFileEntity terms = file("tr.pdf", UploadedFileType.TERMS_OF_REFERENCE);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(
                new ReadRequirement("edital", RequirementCategory.TAX_AND_LABOR, "Regularidade com o FGTS e a CNDT.", 11),
                new ReadRequirement("TR", RequirementCategory.TECHNICAL, "Atestado de 60 licenças.", 33)
        ), List.of()));

        requirementService.requirementsOf(biddingOf(notice, terms));

        entityManager.flush();
        assertThat(requirementRepository.findAll())
                .extracting(RequirementEntity::getDescription)
                .containsExactlyInAnyOrder("Regularidade com o FGTS e a CNDT.", "Atestado de 60 licenças.");
    }

    @Test
    void keepsTheTeamRolesReadWithTheRequirements() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(
                List.of(new ReadRequirement("edital", RequirementCategory.TAX_AND_LABOR, "Regularidade com o FGTS.", 11)),
                List.of(
                        new ReadTeamRole("edital", "Analista-desenvolvedor", null, "Superior em TI e 3 anos de experiência.", ProofMoment.CONTRACT, 63),
                        new ReadTeamRole("edital", "Engenheiro civil", "1", "Registro no CREA.", ProofMoment.HABILITATION, 20)
                )
        ));

        requirementService.requirementsOf(biddingOf(notice));
        List<TeamRoleEntity> teamRoles = requirementService.teamRolesOf(biddingOf(notice));

        assertThat(teamRoles)
                .extracting(TeamRoleEntity::getRole, TeamRoleEntity::getQuantity, TeamRoleEntity::getProofMoment, TeamRoleEntity::getPage)
                .containsExactly(
                        tuple("Analista-desenvolvedor", null, ProofMoment.CONTRACT, 63),
                        tuple("Engenheiro civil", "1", ProofMoment.HABILITATION, 20)
                );
        verify(requirementReader, times(1)).read(anyList());
    }

    @Test
    void rejectsRequirementOfAFileThatWasNotRead() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(
                new ReadRequirement("TR", RequirementCategory.TECHNICAL, "Atestado de 60 licenças.", 33)
        ), List.of()));

        assertThatThrownBy(() -> requirementService.requirementsOf(biddingOf(notice)))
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
