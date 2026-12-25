package com.chatbot.licita.domains.uploadedfile.identification;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFilePageEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class TermsMatcher {

    private static final int TERMS_LENGTH = 3000;
    private static final int EMBEDDED_TERMS_LENGTH = 1500;

    private final IdentificationModel identificationModel;

    public Optional<UploadedFileEntity> noticeOf(UploadedFileEntity terms, List<UploadedFileEntity> notices) {
        String descriptions = IntStream.range(0, notices.size())
                .mapToObj(index -> describe(index + 1, notices.get(index)))
                .collect(Collectors.joining("\n\n"));

        int position = identificationModel.findNoticeOfTerms(textFrom(terms, 1, TERMS_LENGTH), descriptions).position();

        if (position < 1 || position > notices.size()) {
            return Optional.empty();
        }

        return Optional.of(notices.get(position - 1));
    }

    private String describe(int position, UploadedFileEntity notice) {
        BiddingEntity bidding = notice.getBidding();
        String description = "Posição " + position + ": " + identifier(bidding) + " de " + bidding.getAgencyName()
                + ". Objeto: " + bidding.getObject();

        if (notice.getTermsStartPage() == null) {
            return description;
        }

        return description + "\nTermo de referência que acompanha o edital, início: "
                + textFrom(notice, notice.getTermsStartPage(), EMBEDDED_TERMS_LENGTH);
    }

    private String identifier(BiddingEntity bidding) {
        if (bidding.getNumber() == null) {
            return "Processo " + bidding.getProcessNumber();
        }

        return bidding.getModality() + " " + bidding.getNumber() + "/" + bidding.getYear();
    }

    private String textFrom(UploadedFileEntity file, int firstPage, int length) {
        String text = file.getPages()
                .stream()
                .filter(page -> page.getPageNumber() >= firstPage)
                .map(UploadedFilePageEntity::getContent)
                .collect(Collectors.joining(" "))
                .replaceAll("\\s+", " ");

        return text.substring(0, Math.min(text.length(), length));
    }

}
