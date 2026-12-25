package com.chatbot.licita.domains.challenge;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.chunk.PageReference;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChallengeDeadlinesTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 21);
    private static final PageReference PAGE_14 = new PageReference("edital.pdf", "edital", 14);

    private final ChallengeDeadlineReader reader = mock(ChallengeDeadlineReader.class);
    private final ChallengeDeadlines deadlines = new ChallengeDeadlines(reader,
            Clock.fixed(MONDAY.atTime(10, 0).atZone(SAO_PAULO).toInstant(), SAO_PAULO));

    @Test
    void countsBusinessDaysBackFromTheSessionSkippingTheWeekend() {
        BiddingFiles bidding = biddingWithSessionAt(LocalDateTime.of(2027, 1, 12, 9, 0));
        when(reader.read(bidding, ChallengeType.IMPUGNATION)).thenReturn(new FoundDeadline(3, "www.portaldecompraspublicas.com.br", PAGE_14));

        ChallengeDeadline deadline = deadlines.of(bidding, ChallengeType.IMPUGNATION);

        assertThat(deadline).isEqualTo(new ChallengeDeadline(LocalDate.of(2027, 1, 7), PAGE_14,
                "O edital dá até 3 dias úteis antes da sessão para impugnação (edital, p. 14)."
                        + " Com a sessão em 12/01/2027, o último dia é 07/01/2027. Envio: www.portaldecompraspublicas.com.br."));
    }

    @Test
    void warnsWhenTheDeadlineHasPassed() {
        BiddingFiles bidding = biddingWithSessionAt(LocalDateTime.of(2026, 4, 9, 9, 0));
        when(reader.read(bidding, ChallengeType.CLARIFICATION)).thenReturn(new FoundDeadline(3, "", PAGE_14));

        ChallengeDeadline deadline = deadlines.of(bidding, ChallengeType.CLARIFICATION);

        assertThat(deadline.limit()).isEqualTo(LocalDate.of(2026, 4, 6));
        assertThat(deadline.notice()).isEqualTo("O edital dá até 3 dias úteis antes da sessão para pedido de esclarecimento (edital, p. 14)."
                + " Com a sessão em 09/04/2026, o último dia é 06/04/2026, e esse prazo já passou.");
    }

    @Test
    void keepsTheRuleWhenTheBiddingHasNoSession() {
        BiddingFiles bidding = new BiddingFiles(new BiddingEntity(), "Pregão 05/2026", "Pregão 05/2026", List.of());
        when(reader.read(bidding, ChallengeType.IMPUGNATION)).thenReturn(new FoundDeadline(5, "licitacao@orgao.gov.br", PAGE_14));

        ChallengeDeadline deadline = deadlines.of(bidding, ChallengeType.IMPUGNATION);

        assertThat(deadline).isEqualTo(new ChallengeDeadline(null, PAGE_14,
                "O edital dá até 5 dias úteis antes da sessão para impugnação (edital, p. 14)."
                        + " O certame não informa a data da sessão. Envio: licitacao@orgao.gov.br."));
    }

    @Test
    void asksToCheckTheNoticeWhenTheDeadlineWasNotFound() {
        BiddingFiles bidding = biddingWithSessionAt(LocalDateTime.of(2027, 1, 12, 9, 0));
        when(reader.read(bidding, ChallengeType.IMPUGNATION)).thenReturn(FoundDeadline.none());

        assertThat(deadlines.of(bidding, ChallengeType.IMPUGNATION)).isEqualTo(new ChallengeDeadline(null, null,
                "Não encontrei no edital o prazo para impugnação. Confira no edital antes de enviar."));
    }

    private BiddingFiles biddingWithSessionAt(LocalDateTime session) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setSessionAt(session.atZone(SAO_PAULO).toInstant());

        return new BiddingFiles(bidding, "Pregão 05/2026", "Pregão 05/2026", List.of());
    }

}
