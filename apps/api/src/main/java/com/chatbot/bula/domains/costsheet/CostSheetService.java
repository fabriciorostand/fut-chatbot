package com.chatbot.bula.domains.costsheet;

import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CostSheetService {

    private final CostSheetRepository costSheetRepository;
    private final CostSheetDescription costSheetDescription;

    @Transactional
    public void save(CostSheetEntity costSheet, UploadedFileEntity uploadedFile) {
        costSheet.setUploadedFile(uploadedFile);
        costSheetRepository.save(costSheet);
    }

    @Transactional(readOnly = true)
    public List<DescribedCostSheet> currentInChat(UUID chatId) {
        Map<String, CostSheetEntity> lastByBidding = new LinkedHashMap<>();
        costSheetRepository.findAllByChatIdOrderByLastSent(chatId)
                .forEach(costSheet -> lastByBidding.put(costSheet.getUploadedFile().biddingGroup(), costSheet));

        return lastByBidding.values()
                .stream()
                .map(costSheet -> new DescribedCostSheet(costSheet.getUploadedFile(), costSheetDescription.of(costSheet)))
                .toList();
    }

    @Transactional(readOnly = true)
    public String describe(UploadedFileEntity uploadedFile) {
        return costSheetRepository.findByUploadedFileId(uploadedFile.getId())
                .map(costSheetDescription::of)
                .orElseThrow();
    }

}
