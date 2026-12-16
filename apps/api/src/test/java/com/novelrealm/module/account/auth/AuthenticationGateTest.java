package com.novelrealm.module.account.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.PostgresContainerConfiguration;

/**
 * The sign-in end to end, through the security chain and the database: the limits of the attempts (#117), the end of
 * the sessions of an account (#121), and the passwords longer than bcrypt hashes (#136). Each test signs in from an
 * address and with an email of its own, since the counters of the throttle outlive a test.
 */
@SpringBootTest(properties = {
    "app.auth.throttle.login-failures-per-email.attempts=3",
    "app.auth.throttle.login-attempts-per-address.attempts=6",
    "app.auth.throttle.registrations-per-address.attempts=2",
    "app.auth.throttle.password-failures-per-account.attempts=2"})
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class AuthenticationGateTest {

    private static final String PASSWORD = "reader-password-1";
    private static final String NEW_PASSWORD = "reader-password-2";
    private static final String CLIENT_ADDRESS_HEADER = "CF-Connecting-IP";
    private static final String REFRESHED_TOKEN_HEADER = "X-Refreshed-Token";
    private static final AtomicInteger CLIENTS = new AtomicInteger();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private JwtEncoder encoder;

    private final int client = CLIENTS.incrementAndGet();
    private final String address = "203.0.113." + client;
    private final String reader = "reader" + client + "@gate.test";

    @AfterEach
    void deleteTheAccounts() {
        jdbc.sql("DELETE FROM users WHERE email LIKE '%@gate.test'").update();
    }

    @Test
    void anEmailIsRefusedAfterItsWrongPasswordsEvenWithTheRightOne() throws Exception {
        register("Reader", reader, PASSWORD);

        for (int guess = 0; guess < 3; guess++) {
            assertThat(login(reader, "wrong-guess-" + guess).getStatus()).isEqualTo(401);
        }

        MockHttpServletResponse refused = login(reader, PASSWORD);

        assertThat(refused.getStatus()).isEqualTo(429);
        assertThat(refused.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("900");
        assertThat(refused.getContentAsString()).contains("TOO_MANY_ATTEMPTS");
    }

    @Test
    void concurrentWrongPasswordsOfOneEmailPassItsLimitNoFurther() throws Exception {
        register("Reader", reader, PASSWORD);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> guesses = new ArrayList<>();
        ExecutorService clients = Executors.newFixedThreadPool(12);

        try {
            for (int guess = 0; guess < 12; guess++) {
                String from = "198.18." + client + "." + guess;
                MockHttpServletRequestBuilder attempt = credentials(reader, "wrong-guess-" + guess);
                guesses.add(clients.submit(() -> {
                    start.await();

                    return perform(attempt, from).getStatus();
                }));
            }

            start.countDown();
            List<Integer> statuses = new ArrayList<>();

            for (Future<Integer> guess : guesses) {
                statuses.add(guess.get());
            }

            assertThat(statuses).filteredOn(status -> status == 401).hasSize(3);
            assertThat(statuses).filteredOn(status -> status == 429).hasSize(9);
        } finally {
            clients.shutdownNow();
        }
    }

    @Test
    void aClientForgingItsForwardedAddressIsStillCountedByTheAddressCloudflareWrites() throws Exception {
        for (int attempt = 0; attempt < 6; attempt++) {
            String email = "nobody" + attempt + "@gate.test";

            assertThat(perform(credentials(email, PASSWORD).header("X-Forwarded-For", "6.6.6." + attempt)).getStatus())
                    .isEqualTo(401);
        }

        assertThat(perform(credentials("other@gate.test", PASSWORD).header("X-Forwarded-For", "6.6.6.99")).getStatus())
                .isEqualTo(429);
    }

    @Test
    void aClientCreatesTwoAccountsAnHourWhileAnotherClientStillCan() throws Exception {
        assertThat(register("First", "first@gate.test", PASSWORD).getStatus()).isEqualTo(201);
        assertThat(register("Second", "second@gate.test", PASSWORD).getStatus()).isEqualTo(201);

        assertThat(register("Third", "third@gate.test", PASSWORD).getStatus()).isEqualTo(429);
        assertThat(perform(registration("Fourth", "fourth@gate.test", PASSWORD), "198.51.100.7").getStatus())
                .isEqualTo(201);
    }

    @Test
    void theCurrentPasswordIsRefusedAfterTooManyWrongOnes() throws Exception {
        register("Reader", reader, PASSWORD);
        String token = token(login(reader, PASSWORD));

        assertThat(changePassword(token, "wrong-guess-1", NEW_PASSWORD).getStatus()).isEqualTo(403);
        assertThat(changePassword(token, "wrong-guess-2", NEW_PASSWORD).getStatus()).isEqualTo(403);

        assertThat(changePassword(token, PASSWORD, NEW_PASSWORD).getStatus()).isEqualTo(429);
    }

    @Test
    void aPasswordChangeSignsTheOtherDevicesOutAndKeepsTheCallerSignedIn() throws Exception {
        register("Reader", reader, PASSWORD);
        startSessionsLongAgo(reader);
        String phone = tokenIssued(reader, Duration.ofMinutes(2));
        String laptop = tokenIssued(reader, Duration.ofMinutes(1));

        assertThat(status(get("/api/users/me"), phone)).isEqualTo(200);

        MockHttpServletResponse change = changePassword(laptop, PASSWORD, NEW_PASSWORD);
        String renewed = Objects.requireNonNull(change.getHeader(REFRESHED_TOKEN_HEADER));

        assertThat(change.getStatus()).isEqualTo(204);
        assertThat(status(get("/api/users/me"), phone)).isEqualTo(401);
        assertThat(status(get("/api/users/me"), laptop)).isEqualTo(401);
        assertThat(status(get("/api/users/me"), renewed)).isEqualTo(200);
        assertThat(login(reader, NEW_PASSWORD).getStatus()).isEqualTo(200);
    }

    @Test
    void aTokenRenewedJustBeforeAPasswordChangeIsRefusedAfterIt() throws Exception {
        register("Reader", reader, PASSWORD);
        startSessionsAtTheEpoch(reader);
        String owner = token(login(reader, PASSWORD));
        String stolen = tokenIssued(reader, Duration.ofDays(5));
        String renewed = Objects.requireNonNull(perform(get("/api/users/me").header("Authorization", "Bearer " + stolen))
                .getHeader(REFRESHED_TOKEN_HEADER));

        assertThat(status(get("/api/users/me"), renewed)).isEqualTo(200);
        assertThat(changePassword(owner, PASSWORD, NEW_PASSWORD).getStatus()).isEqualTo(204);

        assertThat(status(get("/api/users/me"), renewed)).isEqualTo(401);
        assertThat(status(get("/api/users/me"), stolen)).isEqualTo(401);
    }

    @Test
    void theTokenOfADeletedAccountIsNeitherRenewedNorOpensTheNextAccountOfItsAddress() throws Exception {
        register("Reader", reader, PASSWORD);
        startSessionsLongAgo(reader);
        String old = tokenIssued(reader, Duration.ofDays(5));

        assertThat(status(delete("/api/users/me"), old)).isEqualTo(204);

        MockHttpServletResponse afterDeletion = perform(get("/api/novels").header("Authorization", "Bearer " + old)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "en"));

        assertThat(afterDeletion.getStatus()).isEqualTo(401);
        assertThat(afterDeletion.getHeader(REFRESHED_TOKEN_HEADER)).isNull();
        assertThat(errorBody(afterDeletion).get("code").asString()).isEqualTo("ACCOUNT_DELETED");
        assertThat(errorBody(afterDeletion).get("message").asString()).isEqualTo("This account was deleted.");

        assertThat(register("Stranger", reader, "stranger-password-1").getStatus()).isEqualTo(201);

        MockHttpServletResponse afterReuse = perform(get("/api/users/me").header("Authorization", "Bearer " + old));

        assertThat(afterReuse.getStatus()).isEqualTo(401);
        assertThat(afterReuse.getContentAsString()).isEmpty();
    }

    @Test
    void aPasswordLongerThanBcryptHashesIsRefusedAsInvalidRatherThanFailing() throws Exception {
        assertThat(register("Long", "long@gate.test", "a".repeat(100)).getStatus()).isEqualTo(400);
        assertThat(register("Accent", "accent@gate.test", "é".repeat(40)).getStatus()).isEqualTo(400);
        assertThat(register("Exact", "exact@gate.test", "a".repeat(72)).getStatus()).isEqualTo(201);

        String token = token(login("exact@gate.test", "a".repeat(72)));

        assertThat(changePassword(token, "a".repeat(72), "b".repeat(100)).getStatus()).isEqualTo(400);
    }

    private MockHttpServletResponse register(String pseudo, String email, String password) throws Exception {
        return perform(registration(pseudo, email, password));
    }

    private MockHttpServletResponse login(String email, String password) throws Exception {
        return perform(credentials(email, password));
    }

    private MockHttpServletResponse changePassword(String token, String current, String updated) throws Exception {
        String json =
                JsonMapper.shared().writeValueAsString(Map.of("currentPassword", current, "newPassword", updated));

        return perform(put("/api/users/me/password").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static MockHttpServletRequestBuilder registration(String pseudo, String email, String password) {
        String json =
                JsonMapper.shared().writeValueAsString(Map.of("pseudo", pseudo, "email", email, "password", password));

        return post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private static MockHttpServletRequestBuilder credentials(String email, String password) {
        String json = JsonMapper.shared().writeValueAsString(Map.of("email", email, "password", password));

        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private MockHttpServletResponse perform(MockHttpServletRequestBuilder request) throws Exception {
        return perform(request, address);
    }

    private MockHttpServletResponse perform(MockHttpServletRequestBuilder request, String clientAddress)
            throws Exception {
        return mvc.perform(request.header(CLIENT_ADDRESS_HEADER, clientAddress)).andReturn().getResponse();
    }

    private int status(MockHttpServletRequestBuilder request, String token) throws Exception {
        return perform(request.header("Authorization", "Bearer " + token)).getStatus();
    }

    private static JsonNode errorBody(MockHttpServletResponse refusal) throws Exception {
        return JsonMapper.shared().readTree(refusal.getContentAsString());
    }

    private static String token(MockHttpServletResponse login) throws Exception {
        return JsonMapper.shared().readTree(login.getContentAsString()).get("token").asString();
    }

    /** As if the account had been created a month ago, so that a token can be issued to it in the past. */
    private void startSessionsLongAgo(String email) {
        jdbc.sql("UPDATE users SET sessions_valid_from = now() - interval '30 days' WHERE email = :email")
                .param("email", email).update();
    }

    /** As the migration left the accounts that existed before it, whose tokens carry no sessions claim. */
    private void startSessionsAtTheEpoch(String email) {
        jdbc.sql("UPDATE users SET sessions_valid_from = 'epoch' WHERE email = :email").param("email", email).update();
    }

    /** A token as the API issued it some time ago, before its tokens carried their sessions, signed with its key. */
    private String tokenIssued(String email, Duration ago) {
        Instant issuedAt = Instant.now().minus(ago);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(email)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(Duration.ofDays(7)))
                .build();

        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
