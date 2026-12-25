package com.chatbot.licita.domains.bidding;

import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;
import com.chatbot.licita.domains.uploadedfile.identification.ExtractedBidding;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public record BiddingDetails(

        String agencyName,
        String agencyCnpj,
        String modality,
        String number,
        Integer year,
        String processNumber,
        String object,
        BigDecimal estimatedValue,
        Instant sessionAt

) {

    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    public static BiddingDetails of(ExtractedBidding bidding, String estimatedValue) {
        return new BiddingDetails(
                filled(bidding.agencyName(), 255),
                cnpj(bidding.agencyCnpj()),
                filled(bidding.modality(), 60),
                number(bidding.number()),
                year(bidding.year()),
                filled(bidding.processNumber(), 50),
                filled(bidding.object(), Integer.MAX_VALUE),
                money(estimatedValue),
                sessionAt(bidding.sessionAt())
        );
    }

    public static BiddingDetails of(PncpPurchase purchase) {
        return new BiddingDetails(
                filled(purchase.agency().name(), 255),
                cnpj(purchase.agency().cnpj()),
                filled(purchase.modality().replace(" - ", " "), 60),
                number(purchase.number()),
                purchase.year(),
                filled(purchase.process(), 50),
                filled(purchase.object(), Integer.MAX_VALUE),
                null,
                null
        );
    }

    public boolean identifiesBidding() {
        return agencyName != null && (processNumber != null || number != null && year != null);
    }

    private static String filled(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String text = value.strip();

        return text.substring(0, Math.min(text.length(), maxLength));
    }

    private static String cnpj(String value) {
        String characters = value == null ? "" : value.replaceAll("[^A-Za-z0-9]", "");

        return characters.length() == 14 ? characters : null;
    }

    private static String number(String value) {
        String number = value == null ? "" : value.split("/")[0].replaceFirst("^0+(?=.)", "");

        return filled(number, 20);
    }

    private static Integer year(String value) {
        return value != null && value.matches("\\d{4}") ? Integer.valueOf(value) : null;
    }

    private static BigDecimal money(String value) {
        String amount = value == null ? "" : value;

        if (amount.contains(",")) {
            amount = amount.replace(".", "").replace(",", ".");
        }

        return amount.matches("\\d{1,13}(\\.\\d{1,2})?") ? new BigDecimal(amount) : null;
    }

    private static Instant sessionAt(String value) {
        if (value == null) {
            return null;
        }

        try {
            return LocalDateTime.parse(value, DateTimeFormatter.ISO_DATE_TIME)
                    .atZone(BRASILIA)
                    .toInstant();
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

}
