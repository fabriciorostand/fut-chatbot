package com.chatbot.licita.domains.uploadedfile;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Component
public class SignatureDate {

    private static final Pattern WRITTEN_DATE = Pattern.compile(
            "(?m)^\\p{L}[^\\n,]{1,60}[,–-]\\s*(\\d{1,2})º?\\s+de\\s+(\\p{L}+)\\s+de\\s+(\\d{4})\\.?[ \\t]*$");

    private static final Pattern NUMERIC_DATE = Pattern.compile(
            "(?m)^\\p{L}[^\\n,]{1,60}[,–-]\\s*(\\d{1,2})/(\\d{1,2})/(\\d{4})\\.?[ \\t]*$");

    private static final List<String> MONTHS = List.of(
            "janeiro", "fevereiro", "marco", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    );

    public Optional<LocalDate> latestIn(List<String> pages) {
        String text = String.join("\n", pages);

        return Stream.concat(
                        WRITTEN_DATE.matcher(text).results().map(this::writtenDate),
                        NUMERIC_DATE.matcher(text).results().map(this::numericDate))
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo);
    }

    private LocalDate writtenDate(MatchResult date) {
        int month = MONTHS.indexOf(withoutAccents(date.group(2).toLowerCase())) + 1;

        return dateOf(date.group(1), month, date.group(3));
    }

    private LocalDate numericDate(MatchResult date) {
        return dateOf(date.group(1), Integer.parseInt(date.group(2)), date.group(3));
    }

    private LocalDate dateOf(String day, int month, String year) {
        if (month < 1 || month > 12) {
            return null;
        }

        YearMonth yearMonth = YearMonth.of(Integer.parseInt(year), month);
        int dayOfMonth = Integer.parseInt(day);

        return yearMonth.isValidDay(dayOfMonth) ? yearMonth.atDay(dayOfMonth) : null;
    }

    private String withoutAccents(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }

}
