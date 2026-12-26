package com.chatbot.licita.configs.pncp;

import com.chatbot.licita.domains.biddingresult.pncp.PncpApi;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
@EnableCaching
@EnableScheduling
@EnableResilientMethods
@EnableConfigurationProperties(PncpProperties.class)
public class PncpConfig {

    @Bean
    public CacheManager cacheManager() {
        return new ConcurrentMapCacheManager(PncpApi.PURCHASES_CACHE);
    }

    @Bean
    public PncpApi pncpApi(PncpProperties properties) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
        requestFactory.setReadTimeout(properties.timeout());
        RestClient restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();

        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(PncpApi.class);
    }

}
