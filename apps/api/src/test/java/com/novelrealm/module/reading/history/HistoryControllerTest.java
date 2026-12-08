package com.novelrealm.module.reading.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(controllers = HistoryController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@WithMockUser(HistoryControllerTest.EMAIL)
class HistoryControllerTest {

    static final String EMAIL = "reader@example.com";

    private static final HistoryEntryResponse ENTRY = new HistoryEntryResponse(
            21L, 4, "The Fourth", 7L, "Title", "cover.png", false, 35, Instant.parse("2026-01-02T03:04:05Z"));

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private HistoryService historyService;

    @Test
    void pagesTheHistoryWithTheDefaultsOfTheQuery() {
        when(historyService.getHistory(EMAIL, new HistoryPageRequest(null, null, 0, 20, null)))
                .thenReturn(new PageImpl<>(List.of(ENTRY), PageRequest.of(0, 20), 1));

        assertThat(mvc.get().uri("/api/history"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"content": [{"chapterId": 21, "chapterNumber": 4, "chapterTitle": "The Fourth",
                                      "novelId": 7, "novelTitle": "Title", "novelCoverImageUrl": "cover.png",
                                      "read": false, "scrollPosition": 35, "readAt": "2026-01-02T03:04:05Z"}],
                         "page": 0, "size": 20, "totalElements": 1, "totalPages": 1}
                        """);
    }

    @Test
    void passesTheNovelTheSortAndThePageOfTheQuery() {
        when(historyService.getHistory(EMAIL, new HistoryPageRequest(7L, "novel", 2, 5, null)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 10));

        assertThat(mvc.get().uri("/api/history").param("novelId", "7").param("sort", "novel")
                        .param("page", "2").param("size", "5"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"page\": 2, \"totalElements\": 10}");
    }

    @Test
    void passesTheLatestFlagOfTheQuery() {
        when(historyService.getHistory(EMAIL, new HistoryPageRequest(null, null, 0, 20, true)))
                .thenReturn(new PageImpl<>(List.of(ENTRY), PageRequest.of(0, 20), 1));

        assertThat(mvc.get().uri("/api/history").param("latest", "true"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"totalElements\": 1}");
    }

    @Test
    void rejectsAPageThatIsNotANumber() {
        assertThat(mvc.get().uri("/api/history").param("page", "first")).hasStatus(HttpStatus.BAD_REQUEST);

        verify(historyService, never()).getHistory(any(), any());
    }

    @Test
    void clearsTheWholeHistory() {
        assertThat(mvc.delete().uri("/api/history").with(csrf())).hasStatus(HttpStatus.NO_CONTENT);

        verify(historyService).clearAll(EMAIL);
    }

    @Test
    void clearsTheHistoryOfOneNovel() {
        assertThat(mvc.delete().uri("/api/history/novels/7").with(csrf())).hasStatus(HttpStatus.NO_CONTENT);

        verify(historyService).clearNovel(EMAIL, 7L);
    }
}
