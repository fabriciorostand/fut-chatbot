package com.chatbot.licita.domains.compliance;

import com.chatbot.licita.domains.company.CompanyProfileService;
import com.chatbot.licita.domains.requirement.RequirementCategory;
import com.chatbot.licita.domains.requirement.RequirementEntity;
import com.chatbot.licita.domains.requirement.RequirementService;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class ComplianceService {

    private static final String DECLARATION_REASON = "Basta assinalar a declaração no sistema.";

    private final RequirementService requirementService;
    private final RequirementComparer requirementComparer;
    private final CompanyProfileService companyProfileService;
    private final ReferenceDates referenceDates;

    public Compliance complianceOf(BiddingFiles bidding) {
        ReferenceDate referenceDate = referenceDates.of(bidding.bidding());
        Map<Boolean, List<RequirementEntity>> requirements = requirementService.requirementsOf(bidding)
                .stream()
                .collect(Collectors.partitioningBy(requirement -> requirement.getCategory() == RequirementCategory.DECLARATIONS));
        List<RequirementEntity> compared = requirements.get(false);
        ReadComparisons read = requirementComparer.compare(bidding.description(),
                companyProfileService.describeOn(referenceDate.date()), compared);

        List<RequirementComparison> comparisons = Stream.concat(
                        comparisonsOf(compared, read),
                        requirements.get(true)
                                .stream()
                                .map(declaration -> new RequirementComparison(declaration, ComplianceSituation.NOT_APPLICABLE, DECLARATION_REASON)))
                .toList();

        return new Compliance(referenceDate, comparisons);
    }

    private Stream<RequirementComparison> comparisonsOf(List<RequirementEntity> requirements, ReadComparisons read) {
        Map<Integer, ReadComparisons.ReadComparison> byNumber = read.comparisons()
                .stream()
                .collect(Collectors.toMap(ReadComparisons.ReadComparison::number, Function.identity()));

        return IntStream.range(0, requirements.size())
                .mapToObj(index -> comparisonOf(requirements.get(index), byNumber.get(index + 1), index + 1));
    }

    private RequirementComparison comparisonOf(RequirementEntity requirement, ReadComparisons.ReadComparison read, int number) {
        if (read == null) {
            throw new IllegalStateException("Requirement " + number + " was not compared");
        }

        return new RequirementComparison(requirement, read.situation(), read.reason());
    }

}
