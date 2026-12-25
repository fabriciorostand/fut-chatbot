package com.chatbot.licita.domains.biddingresult.pncp;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record PncpControlNumber(String cnpj, int year, int sequence) {

    private static final Pattern FORMAT = Pattern.compile("(\\d{14})-1-(\\d{1,6})/(\\d{4})");

    public static Optional<PncpControlNumber> of(String text) {
        Matcher matcher = FORMAT.matcher(text);

        if (!matcher.find()) {
            return Optional.empty();
        }

        return Optional.of(new PncpControlNumber(matcher.group(1), Integer.parseInt(matcher.group(3)), Integer.parseInt(matcher.group(2))));
    }

    public String text() {
        return "%s-1-%06d/%d".formatted(cnpj, sequence, year);
    }

}
