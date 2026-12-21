package com.chatbot.bula.domains.message.bidding;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BiddingChooserTest {

    private final BiddingMentions biddingMentions = mock(BiddingMentions.class);
    private final BiddingChooser biddingChooser = new BiddingChooser(biddingMentions);

    private final BiddingFiles linhares = biddingFiles("SAAE de Linhares");
    private final BiddingFiles senate = biddingFiles("Senado Federal");
    private final List<BiddingFiles> both = List.of(linhares, senate);

    @Test
    void keepsTheOnlyBiddingWithoutAskingTheModel() {
        assertThat(biddingChooser.choose("Qual a data da sessão?", List.of(linhares), List.of(), List.of())).containsExactly(linhares);
        verifyNoInteractions(biddingMentions);
    }

    @Test
    void prefersTheBiddingsMentionedInTheMessage() {
        when(biddingMentions.in(anyString(), anyList())).thenReturn(List.of(senate));

        assertThat(biddingChooser.choose("E o Senado?", both, List.of(fileOf(linhares)), List.of(linhares.bidding().getId())))
                .containsExactly(senate);
    }

    @Test
    void usesTheBiddingOfTheFilesSentWithTheMessage() {
        when(biddingMentions.in(anyString(), anyList())).thenReturn(List.of());

        assertThat(biddingChooser.choose("Qual a data da sessão?", both, List.of(fileOf(senate)), List.of(linhares.bidding().getId())))
                .containsExactly(senate);
        assertThat(biddingChooser.choose("Qual a data da sessão?", both, List.of(fileOf(senate), fileOf(linhares)), List.of()))
                .isEmpty();
    }

    @Test
    void continuesWithTheBiddingOfThePreviousAnswerOrChoosesNone() {
        when(biddingMentions.in(anyString(), anyList())).thenReturn(List.of());

        assertThat(biddingChooser.choose("e o pagamento?", both, List.of(), List.of(senate.bidding().getId()))).containsExactly(senate);
        assertThat(biddingChooser.choose("e o pagamento?", both, List.of(), List.of())).isEmpty();
    }

    private BiddingFiles biddingFiles(String agency) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setId(UUID.randomUUID());
        bidding.setAgencyName(agency);

        return new BiddingFiles(bidding, agency, agency, List.of(UUID.randomUUID()));
    }

    private UploadedFileEntity fileOf(BiddingFiles biddingFiles) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setId(UUID.randomUUID());
        file.setBidding(biddingFiles.bidding());

        return file;
    }

}
