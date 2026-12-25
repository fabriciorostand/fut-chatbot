package com.chatbot.licita.domains.uploadedfile.identification;

import com.chatbot.licita.domains.bidding.BiddingDetails;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class FileIdentifier {

    private static final int PAGES_PER_QUESTION = 50;
    private static final int PAGE_BEGINNING_LENGTH = 150;
    private static final int DETAILS_LENGTH = 6000;
    private static final int MAX_VALUE_PASSAGES = 30;

    private static final Pattern VALUE_PASSAGE = Pattern.compile("(?s).{0,200}R\\$\\s*\\d.{0,80}");

    private final IdentificationModel identificationModel;

    public Optional<IdentifiedFile> identify(List<String> pages) {
        List<DocumentStart> starts = IntStream.iterate(0, first -> first < pages.size(), first -> first + PAGES_PER_QUESTION)
                .mapToObj(first -> identificationModel.findDocumentStart(pageBeginnings(pages, first)))
                .toList();
        int noticeStartPage = firstPage(starts, DocumentStart::noticeStartPage);
        int termsStartPage = firstPage(starts, DocumentStart::termsStartPage);

        return UploadedFileType.of(noticeStartPage, termsStartPage)
                .map(type -> new IdentifiedFile(type, termsStartPage == 0 ? null : termsStartPage, detailsOf(pages)));
    }

    private String pageBeginnings(List<String> pages, int first) {
        return IntStream.range(first, Math.min(first + PAGES_PER_QUESTION, pages.size()))
                .mapToObj(index -> "Página " + (index + 1) + ": " + beginning(inOneLine(pages.get(index)), PAGE_BEGINNING_LENGTH))
                .collect(Collectors.joining("\n"));
    }

    private int firstPage(List<DocumentStart> starts, ToIntFunction<DocumentStart> startPage) {
        return starts.stream()
                .mapToInt(startPage)
                .filter(page -> page > 0)
                .findFirst()
                .orElse(0);
    }

    private BiddingDetails detailsOf(List<String> pages) {
        ExtractedBidding bidding = identificationModel.extractBidding(beginning(String.join("\n", pages), DETAILS_LENGTH));

        return BiddingDetails.of(bidding, estimatedValueOf(pages));
    }

    private String estimatedValueOf(List<String> pages) {
        String passages = IntStream.range(0, pages.size())
                .boxed()
                .flatMap(index -> valuePassages(index + 1, pages.get(index)))
                .limit(MAX_VALUE_PASSAGES)
                .collect(Collectors.joining("\n"));

        if (passages.isEmpty()) {
            return "";
        }

        return identificationModel.findEstimatedValue(passages).value();
    }

    private Stream<String> valuePassages(int pageNumber, String page) {
        return VALUE_PASSAGE.matcher(page)
                .results()
                .map(passage -> "Página " + pageNumber + ": " + inOneLine(passage.group()));
    }

    private String inOneLine(String text) {
        return text.replaceAll("\\s+", " ");
    }

    private String beginning(String text, int length) {
        return text.substring(0, Math.min(text.length(), length));
    }

}
