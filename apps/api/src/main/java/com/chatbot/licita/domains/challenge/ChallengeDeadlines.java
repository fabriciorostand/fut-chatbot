package com.chatbot.licita.domains.challenge;

import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
public class ChallengeDeadlines {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ChallengeDeadlineReader challengeDeadlineReader;
    private final Clock clock;

    public ChallengeDeadline of(BiddingFiles bidding, ChallengeType type) {
        FoundDeadline found = challengeDeadlineReader.read(bidding, type);

        if (!found.wasFound()) {
            return new ChallengeDeadline(null, null, "Não encontrei no edital o prazo para " + type.getLabel()
                    + ". Confira no edital antes de enviar.");
        }

        String rule = "O edital dá até " + found.businessDays() + " dias úteis antes da sessão para " + type.getLabel()
                + " (" + found.reference().citation() + ").";
        String channel = found.hasChannel() ? " Envio: " + found.channel() + "." : "";

        if (bidding.bidding() == null || bidding.bidding().getSessionAt() == null) {
            return new ChallengeDeadline(null, found.reference(), rule + " O certame não informa a data da sessão." + channel);
        }

        LocalDate session = LocalDate.ofInstant(bidding.bidding().getSessionAt(), clock.getZone());
        LocalDate limit = businessDaysBefore(session, found.businessDays());

        return new ChallengeDeadline(limit, found.reference(), rule + " Com a sessão em " + session.format(DATE)
                + ", o último dia é " + limit.format(DATE) + passed(limit) + channel);
    }

    private String passed(LocalDate limit) {
        return limit.isBefore(LocalDate.now(clock)) ? ", e esse prazo já passou." : ".";
    }

    private LocalDate businessDaysBefore(LocalDate session, int businessDays) {
        LocalDate day = session;
        int counted = 0;

        while (counted < businessDays) {
            day = day.minusDays(1);

            if (day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY) {
                counted++;
            }
        }

        return day;
    }

}
