package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import jakarta.servlet.ServletException;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.novelrealm.platform.web.RevalidationFilter;

class ChapterRevalidationConfigTest {

    private final RevalidationFilter filter = new ChapterRevalidationConfig().chapterRevalidationFilter();

    @Test
    void theClientsKeepAChapterAndTheChapterListOfANovelAndOfAnEdition() throws ServletException, IOException {
        assertThat(etagOf("/api/chapters/320")).startsWith("W/\"");
        assertThat(etagOf("/api/chapters/novel/19")).startsWith("W/\"");
        assertThat(etagOf("/api/editions/19/chapters")).startsWith("W/\"");
    }

    /** A stream would wait for its end behind the filter. */
    @Test
    void theLiveStreamOfAChapterIsLeftAlone() throws ServletException, IOException {
        assertThat(etagOf("/api/chapters/320/live")).isNull();
    }

    private @Nullable String etagOf(String path) throws ServletException, IOException {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest("GET", path), response,
                (request, answer) -> answer.getOutputStream().write(new byte[] {'[', ']'}));

        return response.getHeader(HttpHeaders.ETAG);
    }
}
