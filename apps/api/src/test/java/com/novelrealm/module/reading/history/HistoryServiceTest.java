package com.novelrealm.module.reading.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.reading.progress.ChapterProgressResponse;
import com.novelrealm.module.reading.progress.ChapterProgressService;

class HistoryServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long USER_ID = 3L;
    private static final ChapterResponse CHAPTER = new ChapterResponse(21L, 7L, 7L, 4, "The Fourth", null, java.time.Instant.EPOCH);
    private static final NovelResponse NOVEL = new NovelResponse(
            7L, "Title", "Author", "Description", "cover.png", NovelStatus.ONGOING, Instant.EPOCH);

    private final ChapterProgressService progressService = mock(ChapterProgressService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final HistoryService service =
            new HistoryService(progressService, userDirectory, chapterCatalog, novelCatalog);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(USER_ID);
    }

    @Test
    void describesEachEntryWithItsChapterAndItsNovel() {
        ChapterProgressResponse progress = new ChapterProgressResponse(CHAPTER.id(), false, 35, Instant.EPOCH);
        when(progressService.historyByNovel(eq(USER_ID), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(progress), PageRequest.of(0, 20), 1));
        when(chapterCatalog.chaptersByIds(List.of(CHAPTER.id()))).thenReturn(Map.of(CHAPTER.id(), CHAPTER));
        when(novelCatalog.novelsByIds(List.of(NOVEL.id()))).thenReturn(Map.of(NOVEL.id(), NOVEL));

        Page<HistoryEntryResponse> page = service.getHistory(EMAIL, new HistoryPageRequest(null, "Novel", null, null, null));

        assertThat(page.getContent()).singleElement().satisfies(entry -> {
            assertThat(entry.chapterNumber()).isEqualTo(4);
            assertThat(entry.chapterTitle()).isEqualTo("The Fourth");
            assertThat(entry.novelTitle()).isEqualTo("Title");
            assertThat(entry.novelCoverImageUrl()).isEqualTo("cover.png");
            assertThat(entry.scrollPosition()).isEqualTo(35);
            assertThat(entry.readAt()).isEqualTo(Instant.EPOCH);
        });
    }

    @Test
    void boundsThePageSize() {
        when(progressService.historyByDate(USER_ID, 7L, PageRequest.of(0, 100))).thenReturn(Page.empty());

        Page<HistoryEntryResponse> page = service.getHistory(EMAIL, new HistoryPageRequest(7L, null, -2, 500, null));

        assertThat(page.getContent()).isEmpty();
    }

    @Test
    void keepsTheLatestReadingOfEachNovelWhenAsked() {
        when(progressService.latestHistoryByDate(USER_ID, null, PageRequest.of(0, 20))).thenReturn(Page.empty());

        service.getHistory(EMAIL, new HistoryPageRequest(null, null, null, null, true));

        verify(progressService).latestHistoryByDate(USER_ID, null, PageRequest.of(0, 20));
    }

    @Test
    void clearsTheProgressOfTheReader() {
        service.clearAll(EMAIL);

        verify(progressService).forgetAll(USER_ID);
    }

    @Test
    void clearsTheProgressOfTheReaderInOneNovel() {
        service.clearNovel(EMAIL, 7L);

        verify(progressService).forgetNovel(USER_ID, 7L);
    }
}
