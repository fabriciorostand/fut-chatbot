package com.chatbot.bula.domains.costsheet;

import com.chatbot.bula.domains.collectiveagreement.CollectiveAgreementService;
import com.chatbot.bula.domains.collectiveagreement.FloorEntity;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CostSheetService {

    private final CostSheetRepository costSheetRepository;
    private final CostSheetDescription costSheetDescription;
    private final CollectiveAgreementService collectiveAgreementService;

    @Transactional
    public void save(CostSheetEntity costSheet, UploadedFileEntity uploadedFile) {
        costSheet.setUploadedFile(uploadedFile);
        costSheetRepository.save(costSheet);
    }

    @Transactional(readOnly = true)
    public List<DescribedCostSheet> currentInChat(UUID chatId) {
        return lastOfEachBidding(chatId)
                .stream()
                .map(costSheet -> new DescribedCostSheet(costSheet.getUploadedFile(), describeWithFloors(costSheet)))
                .toList();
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
    public String describe(UploadedFileEntity uploadedFile) {
        return costSheetRepository.findByUploadedFileId(uploadedFile.getId())
                .map(costSheetDescription::of)
                .orElseThrow();
    }

    private Collection<CostSheetEntity> lastOfEachBidding(UUID chatId) {
        Map<String, CostSheetEntity> lastByBidding = new LinkedHashMap<>();
        costSheetRepository.findAllByChatIdOrderByLastSent(chatId)
                .forEach(costSheet -> lastByBidding.put(costSheet.getUploadedFile().biddingGroup(), costSheet));

        return lastByBidding.values();
    }

    private String describeWithFloors(CostSheetEntity costSheet) {
        List<FloorEntity> floors = collectiveAgreementService.floorsInForce();

        return costSheetDescription.of(costSheet) + "\n\n" + costSheetDescription.comparedWithFloors(costSheet, floors);
    }

}
