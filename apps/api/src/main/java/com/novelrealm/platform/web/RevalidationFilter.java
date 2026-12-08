package com.novelrealm.platform.web;

import java.io.InputStream;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.Ordered;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.web.filter.ShallowEtagHeaderFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * Lets a client keep the responses of the given paths and ask for them again with {@code If-None-Match}: they leave
 * with {@code Cache-Control: max-age=0, private} and the ETag of their body, rather than the {@code no-store} the
 * security chain writes on every other response, and a request that names that ETag receives a 304 without a body.
 * The server still builds the response; only the transfer is saved.
 *
 * <p>Stale from the start, a kept response is revalidated at each use as {@code no-cache} would have it, but a client
 * that cannot reach the server may still show it when it asks for a stale answer, which {@code no-cache} forbids: the
 * app shows a title and its chapters offline that way.
 *
 * <p>Only the given paths, because the filter holds the whole body until it is written, which would stop the events
 * of a stream. The ETag is weak because Tomcat never compresses a response with a strong one; a handler may name its
 * own, which saves hashing the body and lets it answer a 304 itself before it builds one. A response that sets a
 * cookie, such as one that renews the token, is never kept: a client that revalidated it later would receive the
 * stored token again, older than its own or of the account signed in before.
 */
public class RevalidationFilter extends ShallowEtagHeaderFilter implements Ordered {

    private static final String REVALIDATED = Objects.requireNonNull(revalidated().getHeaderValue());

    private final List<PathPattern> paths;

    /** Kept by the client, stale from the start: it asks again at each use, and may show it offline. */
    public static CacheControl revalidated() {
        return CacheControl.maxAge(Duration.ZERO).cachePrivate();
    }

    /** Patterns such as {@code /api/chapters/{id}}; a variable matches a single segment. */
    public RevalidationFilter(String... paths) {
        this.paths = Arrays.stream(paths).map(PathPatternParser.defaultInstance::parse).toList();

        setWriteWeakETag(true);
    }

    /** After the security chain, which renews the token on its way in. */
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        PathContainer path = PathContainer.parsePath(request.getRequestURI());

        return !HttpMethod.GET.matches(request.getMethod())
                || paths.stream().noneMatch(pattern -> pattern.matches(path));
    }

    @Override
    protected boolean isEligibleForEtag(
            HttpServletRequest request, HttpServletResponse response, int responseStatusCode, InputStream inputStream) {
        if (response.containsHeader(HttpHeaders.SET_COOKIE)
                || !super.isEligibleForEtag(request, response, responseStatusCode, inputStream)) {
            return false;
        }

        response.setHeader(HttpHeaders.CACHE_CONTROL, REVALIDATED);

        return true;
    }
}
