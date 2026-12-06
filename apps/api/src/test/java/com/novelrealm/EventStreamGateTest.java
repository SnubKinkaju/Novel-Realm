package com.novelrealm;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import com.novelrealm.platform.stream.EventStreamService;

/**
 * A stream of server-sent events on the real server, from the request that opens it to the async dispatch that ends
 * it, which the server runs on a thread of its own: its headers leave at once, its event arrives, and it ends without
 * a security error. MockMvc runs that dispatch on the thread of the request and cannot show it. The token comes from
 * the header of the app and from the cookie of the web site.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class EventStreamGateTest {

    private static final String EMAIL = "stream-reader@example.com";
    private static final String COOKIE = "access_token";
    private static final String REFUSED = "Unable to handle the Spring Security Exception";
    private static final int EVENT_LINES = 5;

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private EventStreamService streams;

    private long novelId;
    private long chapterId;

    /** A token opens a stream only while an account holds its subject. */
    @BeforeEach
    void publishAChapterToAReader() {
        jdbc.update("""
                INSERT INTO users (pseudo, email, password, provider, created_at, updated_at)
                VALUES ('Stream reader', ?, 'hash', 'LOCAL', now(), now())
                """, EMAIL);
        novelId = jdbc.queryForObject("""
                INSERT INTO novels (title, author, description, status, created_at, updated_at)
                VALUES ('Novel', 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id
                """, Long.class);
        chapterId = jdbc.queryForObject("""
                INSERT INTO chapters (novel_id, chapter_number, title, content, created_at, updated_at)
                VALUES (?, 1, 'Chapter', 'Text', now(), now()) RETURNING id
                """, Long.class, novelId);
    }

    /** The server commits what it is given, outside any transaction of the test: the other tests share its database. */
    @AfterEach
    void removeTheChapterAndTheReader() {
        jdbc.update("DELETE FROM chapters WHERE id = ?", chapterId);
        jdbc.update("DELETE FROM novels WHERE id = ?", novelId);
        jdbc.update("DELETE FROM users WHERE email = ?", EMAIL);
    }

    @Test
    void theAppFollowsTheStreamToItsEndWithItsBearerToken(CapturedOutput output) throws Exception {
        HttpRequest request = live().header(HttpHeaders.AUTHORIZATION, "Bearer " + token()).build();

        List<String> received = followToItsEnd(request);

        assertThat(received).containsExactly(":ping", "", "event:discussion", "data:changed", "");
        assertThat(output).doesNotContain(REFUSED);
    }

    @Test
    void theWebSiteFollowsTheStreamToItsEndWithItsCookie(CapturedOutput output) throws Exception {
        HttpRequest request = live().header(HttpHeaders.COOKIE, COOKIE + "=" + token()).build();

        List<String> received = followToItsEnd(request);

        assertThat(received).containsExactly(":ping", "", "event:discussion", "data:changed", "");
        assertThat(output).doesNotContain(REFUSED);
    }

    @Test
    void aStreamWithoutATokenIsUnauthorized() throws Exception {
        HttpResponse<String> response = client.send(live().build(), HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(401);
    }

    /**
     * Opens the stream, sends one event once it is open, reads it, then ends the stream from the server and reads on
     * to the end of the response.
     */
    private List<String> followToItsEnd(HttpRequest request) throws Exception {
        CompletableFuture<HttpResponse<Stream<String>>> opening =
                client.sendAsync(request, HttpResponse.BodyHandlers.ofLines());
        HttpResponse<Stream<String>> response = opening.get(10, TimeUnit.SECONDS);
        assertThat(response.statusCode()).isEqualTo(200);

        String topic = "chapter:" + chapterId;
        Iterator<String> lines = response.body().iterator();
        List<String> received = new ArrayList<>();
        streams.publish(topic, "discussion", () -> "changed");

        CompletableFuture.runAsync(() -> {
            while (received.size() < EVENT_LINES) {
                received.add(lines.next());
            }
        }).get(10, TimeUnit.SECONDS);

        streams.close(topic);

        boolean ended = CompletableFuture.supplyAsync(() -> !lines.hasNext()).get(10, TimeUnit.SECONDS);
        assertThat(ended).isTrue();

        return received;
    }

    private HttpRequest.Builder live() {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/chapters/" + chapterId + "/live"))
                .header(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE)
                .timeout(Duration.ofSeconds(10));
    }

    private String token() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(EMAIL)
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofHours(1)))
                .build();

        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
