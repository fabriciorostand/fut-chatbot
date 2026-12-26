package com.chatbot.licita.configs.pncp;

import com.chatbot.licita.domains.biddingresult.pncp.PncpApi;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PncpCacheCleaner {

    @Scheduled(initialDelayString = "${pncp.purchases-kept-for}", fixedDelayString = "${pncp.purchases-kept-for}")
    @CacheEvict(cacheNames = PncpApi.PURCHASES_CACHE, allEntries = true)
    public void forgetPurchases() {
    }

}
