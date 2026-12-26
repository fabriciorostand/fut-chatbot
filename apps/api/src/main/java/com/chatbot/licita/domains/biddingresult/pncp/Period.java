package com.chatbot.licita.domains.biddingresult.pncp;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

public record Period(LocalDate start, LocalDate end) {

    public static Period of(int year) {
        return new Period(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    public List<Period> splitEvery(int months) {
        return Stream.iterate(start, date -> !date.isAfter(end), date -> date.plusMonths(months))
                .map(date -> new Period(date, date.plusMonths(months).minusDays(1)).until(end))
                .toList();
    }

    public Period until(LocalDate limit) {
        return end.isAfter(limit) ? new Period(start, limit) : this;
    }

}
