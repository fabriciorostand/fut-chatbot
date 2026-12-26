package com.chatbot.licita.domains.biddingresult.pncp;

import com.chatbot.licita.configs.pncp.PncpCacheCleaner;
import com.chatbot.licita.configs.pncp.PncpConfig;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PncpApiLimitTest {

    private static final String CNPJ = "27834977000160";
    private static final String EMPTY_PAGE = "{\"data\": [], \"paginasRestantes\": 0}";

    private final AtomicInteger requests = new AtomicInteger();
    private HttpServer server;
    private ApplicationContextRunner application;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.start();
        application = new ApplicationContextRunner()
                .withUserConfiguration(PncpConfig.class, PncpCacheCleaner.class)
                .withPropertyValues(
                        "pncp.base-url=http://localhost:" + server.getAddress().getPort(),
                        "pncp.timeout=5s",
                        "pncp.purchases-kept-for=1h",
                        "pncp.limit.wait=10ms",
                        "pncp.limit.max-retries=3");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void waitsAndAsksAgainWhenThePortalRefusesForExcess() {
        refuse(2, 429);

        application.run(context -> {
            assertThat(purchases(context.getBean(PncpApi.class), 1)).contains(new PncpPurchasePage(List.of(), 0));
            assertThat(requests).hasValue(3);
        });
    }

    @Test
    void givesUpWhenThePortalKeepsRefusing() {
        refuse(100, 429);

        application.run(context -> {
            assertThatThrownBy(() -> context.getBean(PncpApi.class).unitsOf(CNPJ)).isInstanceOf(HttpClientErrorException.TooManyRequests.class);
            assertThat(requests).hasValue(4);
        });
    }

    @Test
    void doesNotRepeatAQueryThatFailedForAnotherReason() {
        refuse(100, 500);

        application.run(context -> {
            assertThatThrownBy(() -> context.getBean(PncpApi.class).unitsOf(CNPJ)).isInstanceOf(HttpServerErrorException.class);
            assertThat(requests).hasValue(1);
        });
    }

    @Test
    void readsTheSamePurchasesOnlyOnceUntilTheyAreForgotten() {
        refuse(0, 429);

        application.run(context -> {
            PncpApi pncpApi = context.getBean(PncpApi.class);

            purchases(pncpApi, 1);
            purchases(pncpApi, 1);
            assertThat(requests).hasValue(1);

            purchases(pncpApi, 2);
            assertThat(requests).hasValue(2);

            context.getBean(PncpCacheCleaner.class).forgetPurchases();
            purchases(pncpApi, 1);
            assertThat(requests).hasValue(3);
        });
    }

    @Test
    void doesNotKeepARefusal() {
        refuse(4, 429);

        application.run(context -> {
            PncpApi pncpApi = context.getBean(PncpApi.class);

            assertThatThrownBy(() -> purchases(pncpApi, 1)).isInstanceOf(HttpClientErrorException.TooManyRequests.class);
            assertThat(purchases(pncpApi, 1)).isPresent();
        });
    }

    private Optional<PncpPurchasePage> purchases(PncpApi pncpApi, int page) {
        return pncpApi.purchasesOf(CNPJ, 6, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), page, 50);
    }

    private void refuse(int times, int status) {
        byte[] body = EMPTY_PAGE.getBytes(StandardCharsets.UTF_8);

        server.createContext("/", exchange -> {
            boolean refused = requests.incrementAndGet() <= times;
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(refused ? status : 200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }

}
