package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.filter.OncePerRequestFilter;

@WebMvcTest(controllers = ChapterController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = OncePerRequestFilter.class))
class ChapterControllerTest {

    private static final int MULTIPLE_CHOICES = 300;

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ChapterCatalogService chapterCatalogService;

    @Test
    @WithMockUser
    void listsTheChaptersOfANovelWithoutTheirText() {
        when(chapterCatalogService.indexOf(3L)).thenReturn(new ChapterIndexService.ChapterIndex(
                List.of(new ChapterResponse(10L, 3L, 1, "Opening", Instant.EPOCH)), "W/\"abc\""));

        assertThat(mvc.get().uri("/api/chapters/novel/3"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        [{"id": 10, "novelId": 3, "chapterNumber": 1, "title": "Opening",
                          "createdAt": "1970-01-01T00:00:00Z"}]""");
        assertThat(mvc.get().uri("/api/chapters/novel/3").header(HttpHeaders.IF_NONE_MATCH, "W/\"abc\""))
                .hasStatus(HttpStatus.NOT_MODIFIED);
    }

    @Test
    @WithMockUser
    void readsAChapterWithItsText() {
        when(chapterCatalogService.requireDetail(10L)).thenReturn(new ChapterDetailResponse(
                10L, 3L, 1, "Opening", "Once upon a time", Instant.parse("2026-11-02T08:00:00Z")));

        assertThat(mvc.get().uri("/api/chapters/10"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        {"id": 10, "content": "Once upon a time", "createdAt": "2026-11-02T08:00:00Z"}""");
    }

    @Test
    @WithMockUser
    void answers404ForAnUnknownChapter() {
        when(chapterCatalogService.requireDetail(99L)).thenThrow(new ChapterNotFoundException(99L));

        assertThat(mvc.get().uri("/api/chapters/99"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .isLenientlyEqualTo("{\"status\": 404, \"message\": \"Aucun chapitre trouvé avec l'id 99\"}");
    }

    /** The security configuration of the account module answers 401; this slice only proves the call is refused. */
    @Test
    void refusesAnAnonymousReader() {
        assertThat(mvc.get().uri("/api/chapters/10")).satisfies(result ->
                assertThat(result.getResponse().getStatus()).isGreaterThanOrEqualTo(MULTIPLE_CHOICES));

        verifyNoInteractions(chapterCatalogService);
    }
}
