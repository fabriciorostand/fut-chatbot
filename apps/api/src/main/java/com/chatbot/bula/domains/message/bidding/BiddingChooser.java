package com.chatbot.bula.domains.message.bidding;

import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BiddingChooser {

    private final BiddingMentions biddingMentions;

    public List<BiddingFiles> choose(String question,
                                     List<BiddingFiles> biddings,
                                     List<UploadedFileEntity> messageFiles,
                                     List<UUID> previousBiddingIds) {
        if (biddings.size() == 1) {
            return biddings;
        }

        List<BiddingFiles> mentioned = biddingMentions.in(question, biddings);

        if (!mentioned.isEmpty()) {
            return mentioned;
        }

        List<BiddingFiles> sent = biddings.stream()
                .filter(bidding -> messageFiles.stream().anyMatch(bidding::includes))
                .toList();

        if (!sent.isEmpty()) {
            return sent.size() == 1 ? sent : List.of();
        }

        return biddings.stream()
                .filter(bidding -> bidding.bidding() != null)
                .filter(bidding -> previousBiddingIds.contains(bidding.bidding().getId()))
                .toList();
    }

}
