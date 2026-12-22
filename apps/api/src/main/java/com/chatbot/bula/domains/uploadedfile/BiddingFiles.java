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

        return new BiddingFiles(bidding, bidding.label(), descriptionOf(bidding), fileIds);
    }

    public boolean includes(UploadedFileEntity file) {
        if (fileIds.contains(file.getId())) {
            return true;
        }

        return bidding != null && file.getBidding() != null && bidding.getId().equals(file.getBidding().getId());
    }

    private static String descriptionOf(BiddingEntity bidding) {
        if (bidding.getObject() == null) {
            return bidding.label();
        }

        return bidding.label() + " - " + bidding.getObject();
    }

}
