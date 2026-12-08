package com.novelrealm.module.reading.progress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.module.catalog.chapter.ChapterNotFoundException;

@WebMvcTest(controllers = ChapterProgressController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@WithMockUser(ChapterProgressControllerTest.EMAIL)
class ChapterProgressControllerTest {

    static final String EMAIL = "reader@example.com";

    private static final ChapterProgressResponse PROGRESS =
            new ChapterProgressResponse(21L, true, 100, Instant.parse("2026-01-02T03:04:05Z"));
    private static final String PROGRESS_JSON = """
            {"chapterId": 21, "read": true, "scrollPosition": 100, "readAt": "2026-01-02T03:04:05Z"}""";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ChapterProgressService progressService;

    @Test
    void marksAChapterRead() {
        when(progressService.setRead(EMAIL, 21L, true)).thenReturn(PROGRESS);

        assertThat(mvc.put().uri("/api/progress/chapters/21").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"read\":true}"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo(PROGRESS_JSON);
    }

    @Test
    void rejectsAMarkWithoutItsStatus() {
        assertThat(mvc.put().uri("/api/progress/chapters/21").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verify(progressService, never()).setRead(any(), any(), any(Boolean.class));
    }

    @Test
    void answersNotFoundForAnUnknownChapter() {
        when(progressService.setRead(EMAIL, 99L, true)).thenThrow(new ChapterNotFoundException(99L));

        assertThat(mvc.put().uri("/api/progress/chapters/99").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"read\":true}"))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void marksABatchOfChapters() {
        BatchMarkChaptersReadRequest request = new BatchMarkChaptersReadRequest(List.of(21L, 22L), true);
        when(progressService.setReadBatch(EMAIL, request)).thenReturn(List.of(PROGRESS));

        assertThat(mvc.put().uri("/api/progress/chapters/batch").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chapterIds\":[21,22],\"read\":true}"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("[" + PROGRESS_JSON + "]");
    }

    @Test
    void rejectsAnEmptyBatch() {
        assertThat(mvc.put().uri("/api/progress/chapters/batch").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chapterIds\":[],\"read\":true}"))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verify(progressService, never()).setReadBatch(any(), any());
    }

    @Test
    void rejectsABatchOverItsBound() {
        String ids = LongStream.rangeClosed(1, BatchMarkChaptersReadRequest.MAX_CHAPTERS + 1)
                .mapToObj(Long::toString)
                .collect(Collectors.joining(","));

        assertThat(mvc.put().uri("/api/progress/chapters/batch").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chapterIds\":[" + ids + "],\"read\":true}"))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verify(progressService, never()).setReadBatch(any(), any());
    }

    @Test
    void rejectsAPositionBeyondTheEndOfTheChapter() {
        assertThat(mvc.put().uri("/api/progress/chapters/21/position").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"percent\":101}"))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verify(progressService, never()).savePosition(any(), any(), any(Integer.class));
    }

    @Test
    void savesThePositionInTheChapter() {
        when(progressService.savePosition(EMAIL, 21L, 100)).thenReturn(PROGRESS);

        assertThat(mvc.put().uri("/api/progress/chapters/21/position").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"percent\":100}"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.read").isEqualTo(true);
    }

    @Test
    void returnsTheProgressOfANovel() {
        when(progressService.getNovelProgress(EMAIL, 7L)).thenReturn(List.of(PROGRESS));

        assertThat(mvc.get().uri("/api/progress/novels/7"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("[" + PROGRESS_JSON + "]");
    }

    @Test
    void summarizesTheReadChaptersPerNovel() {
        when(progressService.getSummary(EMAIL)).thenReturn(List.of(new NovelProgressSummaryResponse(7L, 10, 3)));

        assertThat(mvc.get().uri("/api/progress/summary"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("[{\"novelId\": 7, \"totalChapters\": 10, \"readChapters\": 3}]");
    }
}
