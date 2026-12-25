package com.chatbot.licita.domains.assistant;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class ChatBriefing {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String NONE = "nenhum";

    private final Clock clock;

    public Map<String, Object> of(List<BiddingFiles> biddings, List<UploadedFileEntity> messageFiles, List<BiddingEntity> previousBiddings) {
        return Map.of(
                "today", LocalDate.now(clock).format(DATE),
                "biddings", numbered(biddings),
                "messageFiles", linesOf(messageFiles, file -> describe(file, biddings)),
                "previousBiddings", linesOf(previousBiddings, this::describe)
        );
    }

    private String numbered(List<BiddingFiles> biddings) {
        if (biddings.isEmpty()) {
            return NONE;
        }

        return IntStream.range(0, biddings.size())
                .mapToObj(position -> position + 1 + ". " + biddings.get(position).description())
                .collect(Collectors.joining("\n"));
    }

    private String describe(UploadedFileEntity file, List<BiddingFiles> biddings) {
        return file.getName() + " (" + file.label() + "), " + biddingOf(file, biddings);
    }

    private String biddingOf(UploadedFileEntity file, List<BiddingFiles> biddings) {
        return IntStream.range(0, biddings.size())
                .filter(position -> biddings.get(position).includes(file))
                .mapToObj(position -> "do certame " + (position + 1))
                .findFirst()
                .orElseGet(() -> file.getBidding() == null ? "certame não identificado" : "do certame " + file.getBidding().label());
    }

    private String describe(BiddingEntity bidding) {
        String pncpNumber = bidding.getPncpNumber() == null ? "" : ", PNCP " + bidding.getPncpNumber();

        return bidding.description() + pncpNumber;
    }

    private <T> String linesOf(List<T> values, Function<T, String> describer) {
        if (values.isEmpty()) {
            return NONE;
        }

        return values.stream()
                .map(value -> "- " + describer.apply(value))
                .collect(Collectors.joining("\n"));
    }

}
