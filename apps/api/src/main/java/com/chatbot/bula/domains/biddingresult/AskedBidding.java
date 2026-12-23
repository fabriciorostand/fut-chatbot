package com.chatbot.bula.domains.biddingresult;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import com.chatbot.bula.domains.biddingresult.pncp.PncpControlNumber;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record AskedBidding(

        List<String> agencyNames,
        String agencyKeyword,
        String modality,
        String number,
        String pncpNumber,
        String fullQuestion

) {

    private static final Pattern NUMBER_AND_YEAR = Pattern.compile("0*(\\d+)\\s*/\\s*(\\d{4})");

    public AskedBidding {
        agencyNames = agencyNames == null ? List.of() : agencyNames.stream()
                .filter(name -> name != null && !name.isBlank())
                .distinct()
                .toList();
        agencyKeyword = Objects.requireNonNullElse(agencyKeyword, "");
        modality = Objects.requireNonNullElse(modality, "");
        number = Objects.requireNonNullElse(number, "");
        pncpNumber = Objects.requireNonNullElse(pncpNumber, "");
    }

    public Optional<PncpControlNumber> controlNumber() {
        return PncpControlNumber.of(pncpNumber);
    }

    public boolean hasNumber() {
        return numberAndYear().matches();
    }

    public String numberWithoutYear() {
        return numberPart(1);
    }

    public int year() {
        return Integer.parseInt(numberPart(2));
    }

    public List<String> missing() {
        List<String> missing = new ArrayList<>();

        if (agencyNames.isEmpty()) {
            missing.add("o órgão");
        }

        if (modality.isBlank()) {
            missing.add("a modalidade");
        }

        if (!hasNumber()) {
            missing.add("o número e o ano");
        }

        return missing;
    }

    public boolean hasNumberOf(BiddingEntity bidding) {
        return hasNumber()
                && numberWithoutYear().equals(bidding.getNumber())
                && Objects.equals(bidding.getYear(), year());
    }

    public String description() {
        String agency = agencyNames.isEmpty() ? "" : agencyNames.get(0);
        String description = String.join(" ", modality, number, agency, pncpNumber)
                .replaceAll("\\s+", " ")
                .strip();

        return description.isEmpty() ? "não informado" : description;
    }

    private String numberPart(int group) {
        Matcher matcher = numberAndYear();
        matcher.matches();

        return matcher.group(group);
    }

    private Matcher numberAndYear() {
        return NUMBER_AND_YEAR.matcher(number.strip());
    }

}
