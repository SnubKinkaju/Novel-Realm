package com.novelrealm.module.reading.progress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterNotFoundException;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

class ChapterProgressServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long USER_ID = 3L;
    private static final long CHAPTER_ID = 21L;

    private final ChapterProgressRepository progressRepository = mock(ChapterProgressRepository.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final WorkMergeLogService mergeLog = mock(WorkMergeLogService.class);
    private final ChapterProgressService service =
            new ChapterProgressService(progressRepository, userDirectory, chapterCatalog, mergeLog);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(USER_ID);
        when(progressRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(progressRepository.saveAllAndFlush(anyList())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void marksTheChapterReadWhenThePositionReachesItsEnd() {
        when(progressRepository.findByUserIdAndChapterId(USER_ID, CHAPTER_ID)).thenReturn(Optional.empty());

        ChapterProgressResponse progress = service.savePosition(EMAIL, CHAPTER_ID, 100);

        assertThat(progress.read()).isTrue();
        assertThat(progress.scrollPosition()).isEqualTo(100);
    }

    @Test
    void keepsAReadChapterReadWhenTheReaderScrollsBack() {
        ChapterProgressEntity existing = new ChapterProgressEntity(USER_ID, CHAPTER_ID);
        existing.setRead(true);
        when(progressRepository.findByUserIdAndChapterId(USER_ID, CHAPTER_ID)).thenReturn(Optional.of(existing));

        ChapterProgressResponse progress = service.savePosition(EMAIL, CHAPTER_ID, 40);

        assertThat(progress.read()).isTrue();
        assertThat(progress.scrollPosition()).isEqualTo(40);
    }

    @Test
    void refusesToStartTheProgressOfAnUnknownChapter() {
        when(progressRepository.findByUserIdAndChapterId(USER_ID, CHAPTER_ID)).thenReturn(Optional.empty());
        when(chapterCatalog.requireChapter(CHAPTER_ID)).thenThrow(new ChapterNotFoundException(CHAPTER_ID));

        assertThatThrownBy(() -> service.setRead(EMAIL, CHAPTER_ID, true))
                .isInstanceOf(ChapterNotFoundException.class);
        verify(progressRepository, never()).saveAndFlush(any());
    }

    @Test
    void marksTheKnownChaptersOfABatchOnceEachInTheOrderAsked() {
        when(chapterCatalog.chaptersByIds(List.of(22L, 99L, 21L, 22L))).thenReturn(Map.of(
                21L, new ChapterResponse(21L, 7L, 7L, 1, "One", null, java.time.Instant.EPOCH),
                22L, new ChapterResponse(22L, 7L, 7L, 2, "Two", null, java.time.Instant.EPOCH)));
        when(progressRepository.findByUserIdAndChapterIdIn(any(), any())).thenReturn(List.of());

        List<ChapterProgressResponse> marked =
                service.setReadBatch(EMAIL, new BatchMarkChaptersReadRequest(List.of(22L, 99L, 21L, 22L), true));

        assertThat(marked).extracting(ChapterProgressResponse::chapterId).containsExactly(22L, 21L);
        assertThat(marked).extracting(ChapterProgressResponse::read).containsOnly(true);
    }

    @Test
    void summarizesEveryNovelWithZeroReadWhenTheReaderReadNothingThere() {
        when(progressRepository.countChaptersPerNovel(USER_ID))
                .thenReturn(List.of(chapterCount(7L, 10, 3), chapterCount(8L, 4, 0)));

        List<NovelProgressSummaryResponse> summary = service.getSummary(EMAIL);

        assertThat(summary).containsExactly(
                new NovelProgressSummaryResponse(7L, 10, 3), new NovelProgressSummaryResponse(8L, 4, 0));
    }

    @Test
    void describesTheHistoryWithThePositionOfEachChapter() {
        PageRequest page = PageRequest.of(0, 20);
        ChapterProgressEntity started = new ChapterProgressEntity(USER_ID, CHAPTER_ID);
        started.setScrollPosition(35);
        when(progressRepository.findHistoryByDate(USER_ID, null, page))
                .thenReturn(new PageImpl<>(List.of(started), page, 1));

        Page<ChapterProgressResponse> history = service.historyByDate(USER_ID, null, page);

        assertThat(history.getContent())
                .containsExactly(new ChapterProgressResponse(CHAPTER_ID, false, 35, started.getReadAt()));
    }

    private static ChapterProgressRepository.NovelChapterCount chapterCount(Long novelId, long total, long read) {
        return new ChapterProgressRepository.NovelChapterCount() {
            @Override
            public Long getNovelId() {
                return novelId;
            }

            @Override
            public long getTotalChapters() {
                return total;
            }

            @Override
            public long getReadChapters() {
                return read;
            }
        };
    }
}
