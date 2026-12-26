package com.chatbot.licita.domains.biddingresult.subagent;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.biddingresult.BiddingOutcome;
import com.chatbot.licita.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.licita.domains.biddingresult.OutcomeStatus;
import com.chatbot.licita.domains.biddingresult.pncp.AskedAgency;
import com.chatbot.licita.domains.biddingresult.pncp.FoundAgencies;
import com.chatbot.licita.domains.biddingresult.pncp.LocatedAgency;
import com.chatbot.licita.domains.biddingresult.pncp.PncpAgency;
import com.chatbot.licita.domains.biddingresult.pncp.PncpAgencyFinder;
import com.chatbot.licita.domains.biddingresult.pncp.PncpCity;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class PncpSubagentDescription {

    private static final int MAX_AGENCIES = 10;
    private static final int MAX_CITIES = 3;

    private final PncpAgencyFinder pncpAgencyFinder;
    private final BiddingOutcomeDescription biddingOutcomeDescription;

    public String describe(AskedAgency asked, FoundAgencies found) {
        if (found.isEmpty()) {
            return "Nenhum órgão com esse nome no cadastro. Tente outra forma do nome.";
        }

        return Stream.of(
                        warningAbout(asked, found.sameName()),
                        listOf("Órgãos com esse nome:", found.sameName()),
                        listOf("Outros órgãos, com nome parecido:", found.similarName()),
                        found.hasMore() ? "Há mais órgãos com nome parecido. Para vê-los, use um nome mais completo." : "")
                .filter(text -> !text.isEmpty())
                .collect(Collectors.joining("\n\n"));
    }

    public String describe(List<PncpPurchase> purchases) {
        if (purchases.isEmpty()) {
            return "Nenhum certame desse órgão com essa modalidade, esse número e esse ano.";
        }

        return "Certames encontrados:\n" + purchases.stream()
                .map(this::describe)
                .collect(Collectors.joining("\n"));
    }

    public String describe(String pncpNumber, BiddingOutcome outcome) {
        return headerOf(pncpNumber, outcome) + "\n\n" + biddingOutcomeDescription.describe(outcome);
    }

    private String headerOf(String pncpNumber, BiddingOutcome outcome) {
        if (outcome.isPublished()) {
            BiddingEntity bidding = outcome.bidding();

            return header(new PncpAgency(bidding.getAgencyCnpj(), bidding.getAgencyName()), bidding.description(), pncpNumber);
        }

        if (outcome.status() == OutcomeStatus.WITHOUT_WINNER) {
            PncpPurchase purchase = outcome.purchases().get(0);

            return header(purchase.agency(), purchase.label() + " - " + purchase.object(), pncpNumber);
        }

        return "Certame: PNCP " + pncpNumber;
    }

    private String header(PncpAgency agency, String bidding, String pncpNumber) {
        return "Órgão consultado: " + describe(pncpAgencyFinder.locate(agency))
                + "\nCertame: " + bidding + ", PNCP " + pncpNumber;
    }

    private String warningAbout(AskedAgency asked, List<LocatedAgency> sameName) {
        boolean foundInState = sameName.stream()
                .anyMatch(agency -> agency.isIn(asked.state()));

        if (!asked.hasState() || sameName.isEmpty() || foundInState) {
            return "";
        }

        return "Nenhum órgão com esse nome foi confirmado em " + asked.state() + ".";
    }

    private String listOf(String title, List<LocatedAgency> agencies) {
        if (agencies.isEmpty()) {
            return "";
        }

        String list = agencies.stream()
                .limit(MAX_AGENCIES)
                .map(agency -> "- " + describe(agency))
                .collect(Collectors.joining("\n"));
        int hidden = agencies.size() - MAX_AGENCIES;

        return title + "\n" + list + (hidden > 0 ? "\n- e mais " + hidden : "");
    }

    private String describe(LocatedAgency located) {
        return located.agency().name() + ", CNPJ " + located.agency().cnpj() + ", " + citiesOf(located.cities());
    }

    private String citiesOf(List<PncpCity> cities) {
        if (cities.isEmpty()) {
            return "cidade não localizada";
        }

        String list = cities.stream()
                .limit(MAX_CITIES)
                .map(PncpCity::label)
                .collect(Collectors.joining(", "));

        return cities.size() > MAX_CITIES ? list + " e outras" : list;
    }

    private String describe(PncpPurchase purchase) {
        return "- " + purchase.label()
                + ", processo " + purchase.process()
                + ", unidade " + purchase.unit().name()
                + ", " + (purchase.hasResult() ? "com resultado" : "sem resultado")
                + ", PNCP " + purchase.controlNumber() + ": " + purchase.object();
    }

}
