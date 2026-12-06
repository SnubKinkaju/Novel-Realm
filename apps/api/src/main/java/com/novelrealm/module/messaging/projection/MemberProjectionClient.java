package com.novelrealm.module.messaging.projection;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.annotation.RequestScope;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import com.novelrealm.module.messaging.access.MessagingAccessService;

@Component
@RequestScope
public class MemberProjectionClient {

    private static final HttpClient TRANSPORT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final RestClient client;

    public MemberProjectionClient(HttpServletRequest request, @Value("${app.jwt.cookie-name}") String cookieName) {
        var factory = new JdkClientHttpRequestFactory(TRANSPORT);
        factory.setReadTimeout(Duration.ofSeconds(4));
        var builder = RestClient.builder().requestFactory(factory).baseUrl("http://127.0.0.1:" + request.getLocalPort());
        String bearer = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (bearer != null) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, bearer);
        } else if (request.getCookies() != null) {
            Arrays.stream(request.getCookies()).filter(cookie -> cookieName.equals(cookie.getName())).map(Cookie::getValue)
                    .findFirst().ifPresent(token -> builder.defaultHeader(HttpHeaders.COOKIE, cookieName + "=" + token));
        }

        client = builder.build();
    }

    public FollowProjection follows(long viewer, long peer, String peerName) {
        var profile = get("/api/members/" + peer + "/profile", Profile.class);
        String cursor = null;

        do {
            var uri = UriComponentsBuilder.fromPath("/api/members/{viewer}/followers")
                    .queryParam("q", "{name}").queryParam("limit", 50);

            if (cursor != null) {
                uri.queryParam("cursor", cursor);
            }

            var page = get(uri.encode().buildAndExpand(viewer, peerName).toUriString(), Followers.class);

            if (page.items().stream().anyMatch(member -> member.id() == peer)) {
                return new FollowProjection(profile.member().relation().equals("FOLLOWING"), true);
            }

            cursor = page.nextCursor();
        } while (cursor != null);

        return new FollowProjection(profile.member().relation().equals("FOLLOWING"), false);
    }

    public String quote(long novel, long quoteId) {
        int page = 0;
        Quotes result;

        do {
            result = get("/api/me/quotes?novelId=" + novel + "&size=50&page=" + page, Quotes.class);
            var match = result.content().stream().filter(quote -> quote.id() == quoteId).findFirst();

            if (match.isPresent()) {
                return match.get().quotedText();
            }

            page++;
        } while (page < result.totalPages());

        throw MessagingAccessService.unavailable();
    }

    private <T> T get(String path, Class<T> type) {
        try {
            T result = client.get().uri(builder -> URI.create(builder.build().toString() + path)).retrieve().body(type);

            if (result != null) {
                return result;
            }
        } catch (HttpClientErrorException.NotFound gone) {
            throw MessagingAccessService.unavailable();
        } catch (RestClientException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "La lecture du profil est indisponible.", unavailable);
        }

        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Lecture indisponible.");
    }

    public record FollowProjection(boolean senderFollows, boolean recipientFollows) {}
    private record Member(long id, String relation) {}
    private record Profile(Member member) {}
    private record Followers(List<Member> items, @Nullable String nextCursor) {}
    private record Quote(long id, String quotedText) {}
    private record Quotes(List<Quote> content, int totalPages) {}
}
