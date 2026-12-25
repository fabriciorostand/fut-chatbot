package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.biddingresult.AskedBidding;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class PncpPurchaseSearch {

    private static final int PAGE_SIZE = 50;
    private static final int DAYS_BEFORE_SESSION = 60;
    private static final int DAYS_AFTER_SESSION = 30;
    private static final int MAX_DAYS = 365;
    private static final int QUARTERS = 4;

    private final PncpApi pncpApi;
    private final PncpAgencySearch pncpAgencySearch;
    private final PncpPurchaseMatcher pncpPurchaseMatcher;
    private final Clock clock;

    public List<PncpPurchase> find(BiddingEntity bidding) {
        if (bidding.getModality() == null) {
            return List.of();
        }

        return Optional.ofNullable(bidding.getAgencyCnpj())
                .or(() -> pncpAgencySearch.cnpjOf(bidding.getAgencyName()))
                .map(cnpj -> find(bidding, cnpj))
                .orElse(List.of());
    }

    public List<PncpPurchase> find(AskedBidding asked, String cnpj) {
        return modalitiesOf(asked.modality())
                .stream()
                .map(modality -> pncpPurchaseMatcher.withNumberOf(asked, purchasesDuring(quartersOf(asked.year()), cnpj, modality)))
                .filter(purchases -> !purchases.isEmpty())
                .findFirst()
                .orElse(List.of());
    }

    private List<PncpPurchase> purchasesDuring(List<Period> periods, String cnpj, int modality) {
        return Flux.fromIterable(periods)
                .flatMapSequential(period -> Mono.fromCallable(() -> purchasesOf(cnpj, List.of(modality), period))
                        .subscribeOn(Schedulers.boundedElastic()))
                .flatMapIterable(purchases -> purchases)
                .collectList()
                .block();
    }

    private List<PncpPurchase> find(BiddingEntity bidding, String cnpj) {
        List<Integer> modalities = modalitiesOf(bidding.getModality());

        return periodsOf(bidding)
                .map(period -> pncpPurchaseMatcher.matching(bidding, purchasesOf(cnpj, modalities, period)))
                .filter(purchases -> !purchases.isEmpty())
                .findFirst()
                .orElse(List.of());
    }

    private List<Period> quartersOf(int year) {
        LocalDate today = LocalDate.now(clock);

        return Stream.iterate(LocalDate.of(year, 1, 1), start -> start.plusMonths(3))
                .limit(QUARTERS)
                .filter(start -> !start.isAfter(today))
                .map(start -> new Period(start, start.plusMonths(3).minusDays(1)))
                .toList();
    }

    private List<Integer> modalitiesOf(String text) {
        String modality = PortalName.of(text).words();
        List<PncpModality> modalities = pncpApi.modalities();
        List<Integer> named = modalitiesWhere(modalities, name -> modality.startsWith(name));

        return named.isEmpty() ? modalitiesWhere(modalities, name -> name.startsWith(modality)) : named;
    }

    private List<Integer> modalitiesWhere(List<PncpModality> modalities, Predicate<String> condition) {
        return modalities.stream()
                .filter(modality -> condition.test(PortalName.of(modality.name()).words()))
                .map(PncpModality::id)
                .toList();
    }

    private Stream<Period> periodsOf(BiddingEntity bidding) {
        LocalDate today = LocalDate.now(clock);

        if (bidding.getSessionAt() == null) {
            return Stream.of(new Period(today.minusDays(MAX_DAYS), today));
        }

        LocalDate session = LocalDate.ofInstant(bidding.getSessionAt(), clock.getZone());
        LocalDate start = session.minusDays(DAYS_BEFORE_SESSION);

        return Stream.of(new Period(start, session.plusDays(DAYS_AFTER_SESSION)), new Period(session.minusDays(MAX_DAYS), start.minusDays(1)))
                .filter(period -> !period.start().isAfter(today))
                .map(period -> period.end().isAfter(today) ? new Period(period.start(), today) : period);
    }

    private List<PncpPurchase> purchasesOf(String cnpj, List<Integer> modalities, Period period) {
        return modalities.stream()
                .flatMap(modality -> purchasesFrom(1, cnpj, modality, period))
                .toList();
    }

    private Stream<PncpPurchase> purchasesFrom(int page, String cnpj, int modality, Period period) {
        return pncpApi.purchasesOf(cnpj, modality, period.start(), period.end(), page, PAGE_SIZE)
                .stream()
                .flatMap(found -> Stream.concat(
                        found.purchases().stream(),
                        found.remainingPages() == 0 ? Stream.empty() : purchasesFrom(page + 1, cnpj, modality, period)));
    }

}
