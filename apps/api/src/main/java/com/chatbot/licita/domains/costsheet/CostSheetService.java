package com.chatbot.licita.domains.costsheet;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.collectiveagreement.CollectiveAgreementService;
import com.chatbot.licita.domains.company.CompanyProfileService;
import com.chatbot.licita.domains.company.MinimumProfits;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CostSheetService {

    private static final String UNKNOWN_COST_SHEET = "Não há planilha com esse número nesta conversa.";

    private final CostSheetRepository costSheetRepository;
    private final CostSheetDescription costSheetDescription;
    private final CollectiveAgreementService collectiveAgreementService;
    private final CompanyProfileService companyProfileService;

    @Transactional
    public void save(CostSheetEntity costSheet, UploadedFileEntity uploadedFile) {
        costSheet.setUploadedFile(uploadedFile);
        costSheetRepository.save(costSheet);
    }

    @Transactional(readOnly = true)
    public List<DescribedCostSheet> currentInChat(UUID chatId) {
        return lastOfEachBidding(chatId)
                .stream()
                .map(costSheet -> new DescribedCostSheet(costSheet.getUploadedFile(), describeForAnswer(costSheet)))
                .toList();
    }

    @Transactional(readOnly = true)
    public String simulateBid(UUID chatId, BigDecimal bid) {
        MinimumProfits minimumProfits = companyProfileService.minimumProfits();

        return lastOfEachBidding(chatId)
                .stream()
                .map(costSheet -> costSheetDescription.simulationOf(costSheet, bid, minimumProfits, estimatedValueOf(costSheet)))
                .collect(Collectors.joining("\n\n"));
    }

    @Transactional(readOnly = true)
    public String bidWithProfit(UUID chatId, BigDecimal profitRate) {
        return lastOfEachBidding(chatId)
                .stream()
                .map(costSheet -> costSheetDescription.bidWithProfit(costSheet, profitRate, estimatedValueOf(costSheet)))
                .collect(Collectors.joining("\n\n"));
    }

    @Transactional(readOnly = true)
    public Optional<DescribedCostSheet> teamOf(BiddingFiles bidding, UUID chatId) {
        return lastOfEachBidding(chatId)
                .stream()
                .filter(costSheet -> bidding.includes(costSheet.getUploadedFile()))
                .map(costSheet -> new DescribedCostSheet(costSheet.getUploadedFile(), costSheetDescription.teamOf(costSheet)))
                .findFirst();
    }

    @Transactional(readOnly = true)
    public String simulateTeam(UUID chatId, int costSheetNumber, Map<String, Integer> quantitiesByRole) {
        List<CostSheetEntity> costSheets = List.copyOf(lastOfEachBidding(chatId));

        if (costSheetNumber < 1 || costSheetNumber > costSheets.size()) {
            return UNKNOWN_COST_SHEET;
        }

        return simulateTeam(costSheets.get(costSheetNumber - 1), quantitiesByRole);
    }

    @Transactional(readOnly = true)
    public String describe(UploadedFileEntity uploadedFile) {
        return costSheetRepository.findByUploadedFileId(uploadedFile.getId())
                .map(costSheetDescription::of)
                .orElseThrow();
    }

    private String simulateTeam(CostSheetEntity costSheet, Map<String, Integer> quantitiesByRole) {
        List<String> roles = costSheet.getRoles()
                .stream()
                .map(CostSheetRole::name)
                .toList();

        if (!roles.containsAll(quantitiesByRole.keySet())) {
            return "Há cargo que não está na planilha. Os cargos dela são: " + String.join("; ", roles) + ".";
        }

        CostSheetEntity simulated = costSheet.withQuantities(quantitiesByRole);

        return costSheetDescription.teamSimulationOf(costSheet, simulated, companyProfileService.minimumProfits(), estimatedValueOf(costSheet));
    }

    private Collection<CostSheetEntity> lastOfEachBidding(UUID chatId) {
        Map<String, CostSheetEntity> lastByBidding = new LinkedHashMap<>();
        costSheetRepository.findAllByChatIdOrderByLastSent(chatId)
                .forEach(costSheet -> lastByBidding.put(costSheet.getUploadedFile().biddingGroup(), costSheet));

        return lastByBidding.values();
    }

    private String describeForAnswer(CostSheetEntity costSheet) {
        return String.join("\n\n",
                costSheetDescription.of(costSheet),
                bidsOf(costSheet),
                costSheetDescription.comparedWithFloors(costSheet, collectiveAgreementService.floorsInForce()));
    }

    private String bidsOf(CostSheetEntity costSheet) {
        return costSheetDescription.bidsOf(costSheet, companyProfileService.minimumProfits(), estimatedValueOf(costSheet));
    }

    private BigDecimal estimatedValueOf(CostSheetEntity costSheet) {
        BiddingEntity bidding = costSheet.getUploadedFile().getBidding();

        return bidding == null ? null : bidding.getEstimatedValue();
    }

}
