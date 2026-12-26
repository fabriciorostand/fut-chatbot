package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.exceptions.InPersonBiddingsUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class PncpPurchaseSearch {

    private static final int PAGE_SIZE = 50;
    private static final int DAYS_BEFORE_SESSION = 60;
    private static final int DAYS_AFTER_SESSION = 30;
    private static final int MAX_DAYS = 365;
    private static final int MONTHS = 3;
    private static final int MONTHS_IN_PERSON = 1;
    private static final int QUERIES_AT_ONCE = 4;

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

    public List<PncpPurchase> find(String cnpj, String modalityName, String number, int year) {
        return findByModality(modalityName, modality ->
                pncpPurchaseMatcher.withNumber(number, year, purchasesDuring(periodsOf(year, modality), cnpj, modality)));
    }

    private List<PncpPurchase> find(BiddingEntity bidding, String cnpj) {
        return findByModality(bidding.getModality(), modality -> firstFound(periodsOf(bidding), period ->
                pncpPurchaseMatcher.matching(bidding, purchasesDuring(acceptedPeriods(period, modality), cnpj, modality))));
    }

    private List<PncpPurchase> findByModality(String modalityName, Function<PncpModality, List<PncpPurchase>> search) {
        Map<Boolean, List<PncpModality>> modalities = modalitiesOf(modalityName).stream()
                .collect(Collectors.partitioningBy(PncpModality::isInPerson));
        List<PncpModality> inPerson = modalities.get(true);
        List<PncpModality> others = modalities.get(false);

        if (others.isEmpty()) {
            return firstFound(inPerson.stream(), search);
        }

        List<PncpPurchase> found = firstFound(others.stream(), search);

        return found.isEmpty() ? findInPerson(inPerson, search) : found;
    }

    private List<PncpPurchase> findInPerson(List<PncpModality> modalities, Function<PncpModality, List<PncpPurchase>> search) {
        try {
            return firstFound(modalities.stream(), search);
        } catch (RestClientException exception) {
            throw new InPersonBiddingsUnavailableException(exception);
        }
    }

    private <T> List<PncpPurchase> firstFound(Stream<T> options, Function<T, List<PncpPurchase>> search) {
        return options.map(search)
                .filter(purchases -> !purchases.isEmpty())
                .findFirst()
                .orElse(List.of());
    }

    private List<PncpPurchase> purchasesDuring(List<Period> periods, String cnpj, PncpModality modality) {
        return Flux.fromIterable(periods)
                .flatMapSequential(period -> Mono.fromCallable(() -> purchasesFrom(1, cnpj, modality.id(), period).toList())
                        .subscribeOn(Schedulers.boundedElastic()), QUERIES_AT_ONCE)
                .flatMapIterable(purchases -> purchases)
                .collectList()
                .block();
    }

    private List<PncpModality> modalitiesOf(String text) {
        String asked = PortalName.of(text).words();
        List<PncpModality> modalities = pncpApi.modalities();
        List<PncpModality> named = modalitiesWhere(modalities, asked::startsWith);

        return named.isEmpty() ? modalitiesWhere(modalities, words -> words.startsWith(asked)) : named;
    }

    private List<PncpModality> modalitiesWhere(List<PncpModality> modalities, Predicate<String> condition) {
        return modalities.stream()
                .filter(modality -> condition.test(modality.words()))
                .toList();
    }

    private List<Period> periodsOf(int year, PncpModality modality) {
        LocalDate today = LocalDate.now(clock);

        return Period.of(year)
                .splitEvery(modality.isInPerson() ? MONTHS_IN_PERSON : MONTHS)
                .stream()
                .filter(period -> !period.start().isAfter(today))
                .toList();
    }

    private List<Period> acceptedPeriods(Period period, PncpModality modality) {
        return modality.isInPerson() ? period.splitEvery(MONTHS_IN_PERSON) : List.of(period);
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
                .map(period -> period.until(today));
    }

    private Stream<PncpPurchase> purchasesFrom(int page, String cnpj, int modality, Period period) {
        return pncpApi.purchasesOf(cnpj, modality, period.start(), period.end(), page, PAGE_SIZE)
                .stream()
                .flatMap(found -> Stream.concat(
                        found.purchases().stream(),
                        found.remainingPages() == 0 ? Stream.empty() : purchasesFrom(page + 1, cnpj, modality, period)));
    }

}
