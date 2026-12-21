package com.chatbot.bula.domains.uploadedfile;

import com.chatbot.bula.domains.bidding.BiddingEntity;

import java.util.List;
import java.util.UUID;

public record BiddingFiles(

        BiddingEntity bidding,
        String label,
        String description,
        List<UUID> fileIds

) {

    public static BiddingFiles of(List<UploadedFileEntity> files) {
        BiddingEntity bidding = files.get(0).getBidding();
        List<UUID> fileIds = files.stream()
                .map(UploadedFileEntity::getId)
                .toList();

        if (bidding == null) {
            String label = "Arquivo " + files.get(0).getName();

            return new BiddingFiles(null, label, label, fileIds);
        }

        return new BiddingFiles(bidding, labelOf(bidding), descriptionOf(bidding), fileIds);
    }

    public boolean includes(UploadedFileEntity file) {
        if (fileIds.contains(file.getId())) {
            return true;
        }

        return bidding != null && file.getBidding() != null && bidding.getId().equals(file.getBidding().getId());
    }

    private static String labelOf(BiddingEntity bidding) {
        String modality = bidding.getModality() == null ? "Certame" : bidding.getModality();
        String number = bidding.getNumber() == null
                ? "processo " + bidding.getProcessNumber()
                : bidding.getNumber() + "/" + bidding.getYear();

        return modality + " " + number + " - " + bidding.getAgencyName();
    }

    private static String descriptionOf(BiddingEntity bidding) {
        if (bidding.getObject() == null) {
            return labelOf(bidding);
        }

        return labelOf(bidding) + " - " + bidding.getObject();
    }

}
