package com.novelrealm.module.catalog.browsing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import jakarta.servlet.ServletException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.novelrealm.platform.web.RevalidationFilter;

class NovelRevalidationConfigTest {

    private final RevalidationFilter filter = new NovelRevalidationConfig().novelRevalidationFilter();

    @Test
    void theClientsKeepThePageOfANovelUntilTheyCanRevalidateIt() throws ServletException, IOException {
        MockHttpServletResponse response = call("/api/novels/19");

        assertThat(response.getHeader(HttpHeaders.ETAG)).startsWith("W/\"");
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=0, private");
    }

    @Test
    void theSearchesAndTheReviewsOfANovelAreLeftAlone() throws ServletException, IOException {
        for (String path : new String[] {"/api/novels", "/api/novels/by-genres", "/api/novels/19/reviews"}) {
            assertThat(call(path).getHeader(HttpHeaders.ETAG)).as(path).isNull();
        }
    }

    private MockHttpServletResponse call(String path) throws ServletException, IOException {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest("GET", path), response,
                (request, answer) -> answer.getOutputStream().write(new byte[] {'{', '}'}));

        return response;
    }
}
