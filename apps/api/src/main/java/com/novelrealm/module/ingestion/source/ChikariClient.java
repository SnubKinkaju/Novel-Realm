package com.novelrealm.module.ingestion.source;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;
import tools.jackson.databind.JsonNode;


/**
 * The HTTP of chikari.moe: GET requests with bounded delays, retried with an exponential backoff on 429, 5xx and
 * network errors, and a {@link SourceUnavailableException} once the retries are spent.
 *
 * <p>The client is built here rather than injected: Spring Boot 4 moved the {@code RestClient.Builder} bean to
 * {@code spring-boot-restclient}, which the web starter does not bring.
 */
@Component
class ChikariClient {

    private static final Logger log = LoggerFactory.getLogger(ChikariClient.class);

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(15);
    private static final long FIRST_BACKOFF_MILLIS = 1_000L;
    private static final long MAX_BACKOFF_MILLIS = 10_000L;

    private final RestClient restClient;
    private final int maxRetries;

    ChikariClient(IngestionProperties properties) {
        this.restClient = RestClient.builder()
                .baseUrl(properties.source().baseUrl())
                .defaultHeader(HttpHeaders.USER_AGENT, properties.source().userAgent())
                .requestFactory(timeBoundedRequestFactory())
                .build();
        this.maxRetries = Math.max(0, properties.maxRetries());
    }

    /**
     * The JSON body of a GET.
     *
     * @param uri         builds the address of the request
     * @param description what is requested, for the logs and the error message
     */
    JsonNode get(Function<UriBuilder, URI> uri, String description) {
        for (int attempt = 0; ; attempt++) {
            try {
                return fetch(uri, description);
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();

                if (!isRetryable(status) || attempt >= maxRetries) {
                    throw new SourceUnavailableException("Source answered " + status + " for " + description, ex);
                }

                backoff(attempt, description, String.valueOf(status));
            } catch (SourceUnavailableException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                if (attempt >= maxRetries) {
                    throw new SourceUnavailableException("Source out of reach for " + description, ex);
                }

                backoff(attempt, description, ex.getClass().getSimpleName());
            }
        }
    }

    private JsonNode fetch(Function<UriBuilder, URI> uri, String description) {
        JsonNode body = restClient.get()
                .uri(uri)
                .retrieve()
                .body(JsonNode.class);
        if (body == null || body.isMissingNode()) {
            throw new SourceUnavailableException("Empty answer of the source for " + description);
        }

        return body;
    }

    private static ClientHttpRequestFactory timeBoundedRequestFactory() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        factory.setReadTimeout(READ_TIMEOUT);

        return factory;
    }

    private static boolean isRetryable(int status) {
        return status == HttpStatus.TOO_MANY_REQUESTS.value() || status >= HttpStatus.INTERNAL_SERVER_ERROR.value();
    }

    /** About 1 s, 2 s, 4 s and so on, at most 10 s. */
    private static void backoff(int attempt, String description, String cause) {
        long millis = Math.min(MAX_BACKOFF_MILLIS, FIRST_BACKOFF_MILLIS * (1L << attempt));
        log.warn("Unstable source ({}) on {}: retrying in {} ms", cause, description, millis);

        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();

            throw new SourceUnavailableException("Interrupted while waiting to retry " + description, ex);
        }
    }
}
