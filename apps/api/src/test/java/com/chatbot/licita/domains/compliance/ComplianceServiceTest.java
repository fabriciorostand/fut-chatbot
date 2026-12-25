package com.chatbot.licita.domains.compliance;

import com.chatbot.licita.domains.company.CompanyProfileService;
import com.chatbot.licita.domains.compliance.ReadComparisons.ReadComparison;
import com.chatbot.licita.domains.requirement.RequirementCategory;
import com.chatbot.licita.domains.requirement.RequirementEntity;
import com.chatbot.licita.domains.requirement.RequirementService;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ComplianceServiceTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);

    private final RequirementService requirementService = mock(RequirementService.class);
    private final RequirementComparer requirementComparer = mock(RequirementComparer.class);
    private final CompanyProfileService companyProfileService = mock(CompanyProfileService.class);
    private final ComplianceService complianceService = new ComplianceService(requirementService, requirementComparer, companyProfileService,
            new ReferenceDates(Clock.fixed(TODAY.atStartOfDay(SAO_PAULO).toInstant(), SAO_PAULO)));

    private final RequirementEntity municipal = requirement(RequirementCategory.TAX_AND_LABOR, "Regularidade municipal.");
    private final RequirementEntity declaration = requirement(RequirementCategory.DECLARATIONS, "Declaração de que não emprega menor.");
    private final RequirementEntity attestation = requirement(RequirementCategory.TECHNICAL, "Atestado de plataforma omnichannel.");
    private final BiddingFiles bidding = new BiddingFiles(null, "Arquivo edital.pdf", "Arquivo edital.pdf", List.of());

    @Test
    void comparesEverythingButTheDeclarationsWithTheProfileOnTheReferenceDate() {
        when(requirementService.requirementsOf(bidding)).thenReturn(List.of(municipal, declaration, attestation));
        when(companyProfileService.describeOn(TODAY)).thenReturn("Perfil");
        when(requirementComparer.compare(anyString(), anyString(), anyList())).thenReturn(new ReadComparisons(List.of(
                new ReadComparison(2, ComplianceSituation.FAILS, "Nenhum atestado de omnichannel."),
                new ReadComparison(1, ComplianceSituation.RESOLVABLE, "A certidão municipal venceu.")
        )));

        Compliance compliance = complianceService.complianceOf(bidding);

        assertThat(compliance.referenceDate().date()).isEqualTo(TODAY);
        assertThat(compliance.comparisons())
                .extracting(RequirementComparison::requirement, RequirementComparison::situation, RequirementComparison::reason)
                .containsExactly(
                        tuple(municipal, ComplianceSituation.RESOLVABLE, "A certidão municipal venceu."),
                        tuple(attestation, ComplianceSituation.FAILS, "Nenhum atestado de omnichannel."),
                        tuple(declaration, ComplianceSituation.NOT_APPLICABLE, "Basta assinalar a declaração no sistema.")
                );
        verify(requirementComparer).compare("Arquivo edital.pdf", "Perfil", List.of(municipal, attestation));
    }

    @Test
    void rejectsARequirementLeftOutOfTheComparison() {
        when(requirementService.requirementsOf(bidding)).thenReturn(List.of(municipal, attestation));
        when(companyProfileService.describeOn(eq(TODAY))).thenReturn("Perfil");
        when(requirementComparer.compare(anyString(), anyString(), anyList())).thenReturn(new ReadComparisons(List.of(
                new ReadComparison(1, ComplianceSituation.RESOLVABLE, "A certidão municipal venceu.")
        )));

        assertThatThrownBy(() -> complianceService.complianceOf(bidding))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Requirement 2 was not compared");
    }

    private RequirementEntity requirement(RequirementCategory category, String description) {
        RequirementEntity requirement = new RequirementEntity();
        requirement.setCategory(category);
        requirement.setDescription(description);

        return requirement;
    }

}
