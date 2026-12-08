package com.novelrealm.module.ingestion.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class ChikariClientTest {

    private static final String LOOPBACK = "127.0.0.1";
    private static final String PATH = "/api/novels";
    private static final int OK = 200;
    private static final int NOT_FOUND = 404;
    private static final int SERVICE_UNAVAILABLE = 503;

    private final AtomicInteger requests = new AtomicInteger();
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void retriesAServerErrorThenReadsTheAnswer() {
        server.createContext(PATH, exchange -> answer(exchange,
                requests.incrementAndGet() == 1 ? SERVICE_UNAVAILABLE : OK, "{\"total\": 3}"));

        assertThat(client(1).get(uri -> uri.path(PATH).build(), "catalog").path("total").asInt()).isEqualTo(3);
        assertThat(requests).hasValue(2);
    }

    @Test
    void givesUpAtOnceOnAClientError() {
        server.createContext(PATH, exchange -> {
            requests.incrementAndGet();
            answer(exchange, NOT_FOUND, "{}");
        });

        assertThatThrownBy(() -> client(3).get(uri -> uri.path(PATH).build(), "catalog"))
                .isInstanceOf(SourceUnavailableException.class)
                .hasMessageContaining("404");
        assertThat(requests).hasValue(1);
    }

    private ChikariClient client(int maxRetries) {
        String baseUrl = "http://" + LOOPBACK + ":" + server.getAddress().getPort();

        return new ChikariClient(new IngestionProperties(true, 0, 24, 10, true, maxRetries,
                new IngestionProperties.Source(baseUrl, "agent")));
    }

    private static void answer(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);

        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
