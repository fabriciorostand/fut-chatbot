package com.chatbot.licita.domains.biddingresult.pncp;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class PncpWinners {

    private static final int PAGE_SIZE = 500;

    private final PncpApi pncpApi;

    public List<PncpWinner> of(PncpPurchase purchase) {
        return itemsOf(purchase)
                .filter(PncpItem::hasResult)
                .flatMap(item -> winnersOf(purchase, item))
                .toList();
    }

    private Stream<PncpItem> itemsOf(PncpPurchase purchase) {
        return IntStream.iterate(1, page -> page + 1)
                .mapToObj(page -> pncpApi.itemsOf(purchase.agency().cnpj(), purchase.year(), purchase.sequence(), page, PAGE_SIZE))
                .takeWhile(items -> !items.isEmpty())
                .flatMap(Collection::stream);
    }

    private Stream<PncpWinner> winnersOf(PncpPurchase purchase, PncpItem item) {
        return pncpApi.resultsOf(purchase.agency().cnpj(), purchase.year(), purchase.sequence(), item.number())
                .stream()
                .filter(PncpItemResult::isWinner)
                .map(result -> new PncpWinner(item, result));
    }

}
