package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.domains.biddingresult.AskedBidding;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class PncpAgencySearch {

    private static final int MAX_PAGES = 15;
    private static final int PAGE_SIZE = 10;

    private final PncpApi pncpApi;
    private final AgencyChooser agencyChooser;

    public Optional<String> cnpjOf(String agencyName) {
        PortalName name = PortalName.of(agencyName).withoutState();
        List<PncpAgency> agencies = agenciesNamed(name);
        List<PncpAgency> sameName = named(name, agencies);

        return headOfficeOf(sameName.isEmpty() ? agencies : sameName);
    }

    public Optional<String> cnpjOf(AskedBidding asked) {
        return asked.agencyNames()
                .stream()
                .map(this::cnpjOf)
                .flatMap(Optional::stream)
                .findFirst()
                .or(() -> chosenCnpjOf(asked));
    }

    private Optional<String> chosenCnpjOf(AskedBidding asked) {
        if (asked.agencyKeyword().isBlank()) {
            return Optional.empty();
        }

        List<PncpAgency> agencies = agenciesNamed(PortalName.of(asked.agencyKeyword()));
        List<String> names = agencies.stream()
                .map(PncpAgency::name)
                .distinct()
                .toList();

        if (names.isEmpty()) {
            return Optional.empty();
        }

        return agencyChooser.choose(String.join(" ou ", asked.agencyNames()), names)
                .flatMap(name -> headOfficeOf(agencies.stream()
                        .filter(agency -> agency.name().equals(name))
                        .toList()));
    }

    private List<PncpAgency> agenciesNamed(PortalName name) {
        return agenciesFrom(1, name).toList();
    }

    private Stream<PncpAgency> agenciesFrom(int page, PortalName name) {
        List<PncpAgency> agencies = pncpApi.agenciesNamed(name.text(), page);

        if (agencies.size() < PAGE_SIZE || page == MAX_PAGES || hasWholeName(name, agencies)) {
            return agencies.stream();
        }

        return Stream.concat(agencies.stream(), agenciesFrom(page + 1, name));
    }

    private boolean hasWholeName(PortalName name, List<PncpAgency> agencies) {
        List<PncpAgency> sameName = named(name, agencies);
        boolean continuesOnNextPage = sameName.contains(agencies.get(agencies.size() - 1));
        boolean onlyBranches = sameName.size() == agencies.size() && isSameAgency(agencies);

        return !sameName.isEmpty() && (!continuesOnNextPage || onlyBranches);
    }

    private List<PncpAgency> named(PortalName name, List<PncpAgency> agencies) {
        return agencies.stream()
                .filter(agency -> PortalName.of(agency.name()).words().equals(name.words()))
                .toList();
    }

    private boolean isSameAgency(List<PncpAgency> agencies) {
        return agencies.stream()
                .map(PncpAgency::root)
                .distinct()
                .count() == 1;
    }

    private Optional<String> headOfficeOf(List<PncpAgency> agencies) {
        return agencies.stream()
                .filter(agency -> isSameAgency(agencies))
                .map(PncpAgency::cnpj)
                .sorted()
                .findFirst();
    }

}
