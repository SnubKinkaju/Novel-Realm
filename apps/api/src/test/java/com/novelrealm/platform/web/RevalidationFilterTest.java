package com.novelrealm.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RevalidationFilterTest {

    private static final String KEPT = "/api/kept/{id}";
    private static final String BODY = "{\"id\": 10, \"content\": \"Once upon a time\"}";

    private final RevalidationFilter filter = new RevalidationFilter(KEPT);

    @Test
    void aResponseOfAGivenPathIsKeptOnConditionOfRevalidatingItByItsWeakEtag() throws ServletException, IOException {
        MockHttpServletResponse response = call(get("/api/kept/10"), writingTheBody());

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=0, private");
        assertThat(response.getHeader(HttpHeaders.ETAG)).startsWith("W/\"");
        assertThat(response.getContentAsString()).isEqualTo(BODY);
    }

    @Test
    void aRequestNamingTheEtagReceivesA304WithoutABody() throws ServletException, IOException {
        String etag = Objects.requireNonNull(call(get("/api/kept/10"), writingTheBody()).getHeader(HttpHeaders.ETAG));
        MockHttpServletRequest again = get("/api/kept/10");

        again.addHeader(HttpHeaders.IF_NONE_MATCH, etag);

        MockHttpServletResponse response = call(again, writingTheBody());

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_NOT_MODIFIED);
        assertThat(response.getContentAsByteArray()).isEmpty();
    }

    /** The security chain writes its {@code no-store} on them once the filter is done. */
    @Test
    void theOtherPathsAndAnErrorAreLeftToTheSecurityDefaults() throws ServletException, IOException {
        FilterChain failing = (request, response) -> {
            ((HttpServletResponse) response).setStatus(HttpServletResponse.SC_NOT_FOUND);
            writingTheBody().doFilter(request, response);
        };

        for (MockHttpServletResponse response : new MockHttpServletResponse[] {
                call(get("/api/kept/10/live"), writingTheBody()),
                call(get("/api/other/10"), writingTheBody()),
                call(get("/api/kept/99"), failing)}) {
            assertThat(response.getHeader(HttpHeaders.ETAG)).isNull();
            assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isNull();
            assertThat(response.getContentAsString()).isEqualTo(BODY);
        }
    }

    @Test
    void aResponseThatSetsACookieIsNeverKept() throws ServletException, IOException {
        FilterChain renewing = (request, response) -> {
            ((HttpServletResponse) response).addHeader(HttpHeaders.SET_COOKIE, "access_token=renewed");
            writingTheBody().doFilter(request, response);
        };

        MockHttpServletResponse response = call(get("/api/kept/10"), renewing);

        assertThat(response.getHeader(HttpHeaders.ETAG)).isNull();
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isNull();
    }

    private MockHttpServletResponse call(MockHttpServletRequest request, FilterChain chain)
            throws ServletException, IOException {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        return response;
    }

    private static MockHttpServletRequest get(String path) {
        return new MockHttpServletRequest("GET", path);
    }

    private static FilterChain writingTheBody() {
        return (request, response) -> {
            response.setContentType("application/json");
            response.getOutputStream().write(BODY.getBytes(StandardCharsets.UTF_8));
        };
    }
}
