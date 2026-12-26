package com.chatbot.licita.domains.biddingresult.pncp;

import java.util.List;

public record LocatedAgency(PncpAgency agency, List<PncpCity> cities) {

    public boolean isIn(String state) {
        return cities.stream().anyMatch(city -> city.isIn(state));
    }

    public boolean mayBeIn(String state) {
        return cities.isEmpty() || isIn(state);
    }

    public LocatedAgency onlyIn(String state) {
        List<PncpCity> citiesOfState = cities.stream()
                .filter(city -> city.isIn(state))
                .toList();

        return new LocatedAgency(agency, citiesOfState);
    }

}
