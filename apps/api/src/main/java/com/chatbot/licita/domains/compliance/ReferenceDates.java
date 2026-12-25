package com.chatbot.licita.domains.compliance;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
public class ReferenceDates {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final long BUSINESS_DAYS_TO_RENEW = 5;

    private final Clock clock;

    public ReferenceDate of(BiddingEntity bidding) {
        LocalDate today = LocalDate.now(clock);

        if (bidding == null || bidding.getSessionAt() == null) {
            return new ReferenceDate(today, "O certame não informa a data da sessão. Conferi a validade das certidões com a data de hoje, "
                    + today.format(DATE) + ".", false);
        }

        LocalDate session = LocalDate.ofInstant(bidding.getSessionAt(), clock.getZone());

        if (session.isBefore(today)) {
            return new ReferenceDate(today, "A sessão deste certame já ocorreu, em " + session.format(DATE)
                    + ". Conferi a validade das certidões com a data de hoje, " + today.format(DATE) + ".", false);
        }

        return new ReferenceDate(session, "A sessão será em " + session.format(DATE) + ". Conferi a validade das certidões nessa data.",
                businessDaysBetween(today, session) <= BUSINESS_DAYS_TO_RENEW);
    }

    private long businessDaysBetween(LocalDate today, LocalDate session) {
        return today.plusDays(1)
                .datesUntil(session.plusDays(1))
                .filter(day -> day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY)
                .count();
    }

}
