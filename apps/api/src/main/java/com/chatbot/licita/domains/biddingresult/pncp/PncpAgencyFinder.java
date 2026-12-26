package com.chatbot.licita.domains.biddingresult.pncp;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Component
@RequiredArgsConstructor
public class PncpAgencyFinder {

    private static final int PAGE_SIZE = 10;
    private static final int MAX_PAGES = 30;
    private static final int MAX_AGENCIES = 40;
    private static final int SIMULTANEOUS_QUERIES = 4;

    private final PncpApi pncpApi;

    public FoundAgencies find(AskedAgency asked) {
        PortalName name = PortalName.of(asked.name()).withoutState();
        List<PncpAgency> agencies = headOfficesOf(agenciesLike(name, asked)).stream()
                .sorted(Comparator.comparing(agency -> !hasSameName(agency, name)))
                .toList();
        List<LocatedAgency> located = locate(agencies.stream()
                .limit(MAX_AGENCIES)
                .toList());
        List<LocatedAgency> sameName = located.stream()
                .filter(found -> hasSameName(found.agency(), name))
                .toList();
        List<LocatedAgency> similarName = located.stream()
                .filter(found -> !hasSameName(found.agency(), name))
                .toList();
        boolean hasMore = agencies.size() > MAX_AGENCIES;

        if (!asked.hasState()) {
            return new FoundAgencies(sameName, similarName, hasMore);
        }

        return new FoundAgencies(preferringState(sameName, asked.state()), possiblyIn(similarName, asked.state()), hasMore);
    }

    public LocatedAgency locate(PncpAgency agency) {
        try {
            List<PncpCity> cities = pncpApi.unitsOf(agency.cnpj()).stream()
                    .map(PncpAgencyUnit::city)
                    .distinct()
                    .sorted(Comparator.comparing(PncpCity::label))
                    .toList();

            return new LocatedAgency(agency, cities);
        } catch (HttpClientErrorException.NotFound exception) {
            return new LocatedAgency(agency, List.of());
        } catch (RestClientException exception) {
            log.warn("PNCP did not tell the city of agency {}", agency.cnpj(), exception);

            return new LocatedAgency(agency, List.of());
        }
    }

    private List<LocatedAgency> locate(List<PncpAgency> agencies) {
        return Flux.fromIterable(agencies)
                .flatMapSequential(agency -> Mono.fromCallable(() -> locate(agency))
                        .subscribeOn(Schedulers.boundedElastic()), SIMULTANEOUS_QUERIES)
                .collectList()
                .block();
    }

    private Stream<PncpAgency> agenciesLike(PortalName name, AskedAgency asked) {
        Stream<PncpAgency> agencies = agenciesFrom(1, name);

        if (!asked.hasCity()) {
            return agencies;
        }

        Stream<PncpAgency> agenciesOfCity = agenciesFrom(1, PortalName.of(asked.city()))
                .filter(agency -> PortalName.of(agency.name()).mainWords().containsAll(name.mainWords()));

        return Stream.concat(agencies, agenciesOfCity);
    }

    private Stream<PncpAgency> agenciesFrom(int page, PortalName name) {
        List<PncpAgency> agencies = pncpApi.agenciesNamed(name.text(), page);

        if (agencies.size() < PAGE_SIZE || page == MAX_PAGES) {
            return agencies.stream();
        }

        return Stream.concat(agencies.stream(), agenciesFrom(page + 1, name));
    }

    private Collection<PncpAgency> headOfficesOf(Stream<PncpAgency> agencies) {
        return agencies.collect(Collectors.toMap(
                        agency -> List.of(agency.name(), agency.root()),
                        Function.identity(),
                        BinaryOperator.minBy(Comparator.comparing(PncpAgency::cnpj)),
                        LinkedHashMap::new))
                .values();
    }

    private boolean hasSameName(PncpAgency agency, PortalName name) {
        return PortalName.of(agency.name())
                .withoutState()
                .mainWords()
                .equals(name.mainWords());
    }

    private List<LocatedAgency> preferringState(List<LocatedAgency> agencies, String state) {
        List<LocatedAgency> agenciesOfState = agencies.stream()
                .filter(agency -> agency.isIn(state))
                .map(agency -> agency.onlyIn(state))
                .toList();

        return agenciesOfState.isEmpty() ? agencies : agenciesOfState;
    }

    private List<LocatedAgency> possiblyIn(List<LocatedAgency> agencies, String state) {
        return agencies.stream()
                .filter(agency -> agency.mayBeIn(state))
                .map(agency -> agency.onlyIn(state))
                .toList();
    }

}
