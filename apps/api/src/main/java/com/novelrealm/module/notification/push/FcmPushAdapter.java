package com.novelrealm.module.notification.push;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.google.auth.oauth2.GoogleCredentials;

/**
 * Sends a message through the HTTP v1 API of FCM: one POST per device, with the OAuth token of the service account,
 * which the library renews before it expires. A message FCM refuses is not retried: the bell keeps the notification,
 * and the app catches up on it when it next opens.
 */
class FcmPushAdapter implements PushPort {

    static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

    private static final Logger log = LoggerFactory.getLogger(FcmPushAdapter.class);

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final String SEND_PATH = "/v1/projects/{projectId}/messages:send";

    // The answers of FCM that mean the token is dead, rather than the message wrong.
    private static final String UNREGISTERED = "UNREGISTERED";
    private static final String SENDER_ID_MISMATCH = "SENDER_ID_MISMATCH";
    private static final String NOT_A_TOKEN = "not a valid FCM registration token";

    private final RestClient restClient;
    private final GoogleCredentials credentials;
    private final String projectId;

    FcmPushAdapter(String endpoint, GoogleCredentials credentials, String projectId) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);

        this.restClient = RestClient.builder().baseUrl(endpoint).requestFactory(requestFactory).build();
        this.credentials = credentials;
        this.projectId = projectId;
    }

    @Override
    public PushStatus send(PushRequest request) {
        try {
            restClient.post()
                    .uri(SEND_PATH, projectId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("message", messageOf(request)))
                    .retrieve()
                    .toBodilessEntity();

            return PushStatus.SENT;
        } catch (RestClientResponseException ex) {
            if (tokenIsGone(ex)) {
                return PushStatus.TOKEN_GONE;
            }

            log.warn("FCM refused a push with {}", ex.getStatusCode().value());

            return PushStatus.FAILED;
        } catch (RestClientException | IOException ex) {
            log.warn("FCM could not be reached: {}", ex.getMessage());

            return PushStatus.FAILED;
        }
    }

    private String accessToken() throws IOException {
        synchronized (credentials) {
            credentials.refreshIfExpired();

            return credentials.getAccessToken().getTokenValue();
        }
    }

    private static Map<String, Object> messageOf(PushRequest request) {
        Map<String, Object> android = Map.of(
                "priority", request.urgent() ? "HIGH" : "NORMAL",
                "collapse_key", request.collapseKey());

        return Map.of("token", request.token(), "data", request.data(), "android", android);
    }

    private static boolean tokenIsGone(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();

        if (ex.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND) || body.contains(UNREGISTERED)) {
            return true;
        }

        return body.contains(SENDER_ID_MISMATCH) || body.contains(NOT_A_TOKEN);
    }
}
