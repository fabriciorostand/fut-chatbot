package com.chatbot.licita.domains.biddingresult;

import com.chatbot.licita.domains.bidding.BiddingDetails;
import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.BiddingRepository;
import com.chatbot.licita.domains.bidding.BiddingService;
import com.chatbot.licita.domains.biddingresult.pncp.PncpAgencySearch;
import com.chatbot.licita.domains.biddingresult.pncp.PncpApi;
import com.chatbot.licita.domains.biddingresult.pncp.PncpControlNumber;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchaseMatcher;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchaseSearch;
import com.chatbot.licita.domains.biddingresult.pncp.PncpWinner;
import com.chatbot.licita.domains.biddingresult.pncp.PncpWinners;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class BiddingResultService {

    private final BiddingRepository biddingRepository;
    private final BiddingService biddingService;
    private final BiddingResultRepository biddingResultRepository;
    private final PncpPurchaseSearch pncpPurchaseSearch;
    private final PncpAgencySearch pncpAgencySearch;
    private final PncpPurchaseMatcher pncpPurchaseMatcher;
    private final PncpApi pncpApi;
    private final PncpWinners pncpWinners;

    @Transactional
    public BiddingOutcome outcomeOf(BiddingEntity bidding) {
        List<BiddingResultEntity> saved = savedResultsOf(bidding);

        if (!saved.isEmpty()) {
            return BiddingOutcome.published(saved);
        }

        return consult(() -> outcomeOf(pncpPurchaseSearch.find(bidding), purchase -> bidding));
    }

    @Transactional
    public BiddingOutcome outcomeOf(AskedBidding asked) {
        Optional<PncpControlNumber> controlNumber = asked.controlNumber();

        if (controlNumber.isPresent()) {
            return outcomeOf(controlNumber.get());
        }

        if (!asked.missing().isEmpty()) {
            return BiddingOutcome.incomplete(asked.missing());
        }

        return consult(() -> pncpAgencySearch.cnpjOf(asked)
                .map(cnpj -> outcomeOf(asked, cnpj))
                .orElse(BiddingOutcome.without(OutcomeStatus.AGENCY_NOT_FOUND)));
    }

    private BiddingOutcome outcomeOf(PncpControlNumber controlNumber) {
        List<BiddingResultEntity> saved = biddingRepository.findFirstByPncpNumberOrderByCreatedAt(controlNumber.text())
                .map(this::savedResultsOf)
                .orElse(List.of());

        if (!saved.isEmpty()) {
            return BiddingOutcome.published(saved);
        }

        return consult(() -> {
            PncpPurchase purchase = pncpApi.purchaseOf(controlNumber.cnpj(), controlNumber.year(), controlNumber.sequence());

            return outcomeOf(List.of(purchase), this::register);
        });
    }

    private BiddingOutcome outcomeOf(AskedBidding asked, String cnpj) {
        List<PncpPurchase> purchases = pncpPurchaseSearch.find(asked, cnpj);
        List<List<PncpPurchase>> biddings = pncpPurchaseMatcher.separate(purchases);

        if (biddings.size() > 1) {
            return BiddingOutcome.several(biddings.stream()
                    .map(published -> published.get(0))
                    .toList());
        }

        return outcomeOf(purchases, this::register);
    }

    private BiddingOutcome outcomeOf(List<PncpPurchase> purchases, Function<PncpPurchase, BiddingEntity> biddingOf) {
        if (purchases.isEmpty()) {
            return BiddingOutcome.without(OutcomeStatus.NOT_FOUND);
        }

        for (PncpPurchase purchase : purchases) {
            List<PncpWinner> winners = pncpWinners.of(purchase);

            if (!winners.isEmpty()) {
                return BiddingOutcome.published(save(biddingOf.apply(purchase), purchase, winners));
            }
        }

        return BiddingOutcome.without(OutcomeStatus.WITHOUT_WINNER);
    }

    private BiddingOutcome consult(Supplier<BiddingOutcome> consultation) {
        try {
            return consultation.get();
        } catch (HttpClientErrorException.NotFound exception) {
            return BiddingOutcome.without(OutcomeStatus.NOT_FOUND);
        } catch (RestClientException exception) {
            log.warn("PNCP did not answer", exception);

            return BiddingOutcome.without(OutcomeStatus.UNAVAILABLE);
        }
    }

    private BiddingEntity register(PncpPurchase purchase) {
        return biddingService.registerPublished(BiddingDetails.of(purchase));
    }

    private List<BiddingResultEntity> savedResultsOf(BiddingEntity bidding) {
        return biddingResultRepository.findAllByBiddingIdOrderByItemNumber(bidding.getId());
    }

    private List<BiddingResultEntity> save(BiddingEntity bidding, PncpPurchase purchase, List<PncpWinner> winners) {
        List<BiddingResultEntity> saved = savedResultsOf(bidding);

        if (!saved.isEmpty()) {
            return saved;
        }

        bidding.setPncpNumber(purchase.controlNumber());
        biddingRepository.save(bidding);

        List<BiddingResultEntity> results = winners.stream()
                .map(winner -> toEntity(bidding, winner))
                .toList();

        return biddingResultRepository.saveAll(results);
    }

    private BiddingResultEntity toEntity(BiddingEntity bidding, PncpWinner winner) {
        BiddingResultEntity result = new BiddingResultEntity();
        result.setBidding(bidding);
        result.setItemNumber(winner.item().number());
        result.setItemDescription(winner.item().description());
        result.setWinnerName(winner.result().supplierName());
        result.setWinnerDocument(winner.result().supplierDocument());
        result.setQuantity(winner.result().quantity());
        result.setUnitPrice(winner.result().unitPrice());
        result.setTotalPrice(winner.result().totalPrice());
        result.setResultDate(winner.result().date());

        return result;
    }

}
