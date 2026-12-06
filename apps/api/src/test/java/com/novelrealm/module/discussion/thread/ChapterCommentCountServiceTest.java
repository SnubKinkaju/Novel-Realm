package com.novelrealm.module.discussion.thread;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelNotFoundException;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository.ChapterCommentCount;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository;

class ChapterCommentCountServiceTest {

    private static final long NOVEL_ID = 7L;

    private final ChapterCommentRepository commentRepository = mock(ChapterCommentRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final ChapterCommentCountService service =
            new ChapterCommentCountService(commentRepository, chapterCatalog, novelCatalog);

    @Test
    void countsTheMessagesOfTheChaptersOfANovel() {
        when(chapterCatalog.chaptersOfNovel(NOVEL_ID)).thenReturn(List.of(
                new ChapterResponse(1L, NOVEL_ID, 1, "One", java.time.Instant.EPOCH), new ChapterResponse(2L, NOVEL_ID, 2, "Two", java.time.Instant.EPOCH)));
        when(commentRepository.countByChapters(List.of(1L, 2L))).thenReturn(List.of(count(2L, 5)));

        assertThat(service.countsByNovel(NOVEL_ID)).isEqualTo(Map.of(2L, 5L));
    }

    @Test
    void countsNothingForANovelWithoutChapters() {
        when(chapterCatalog.chaptersOfNovel(NOVEL_ID)).thenReturn(List.of());

        assertThat(service.countsByNovel(NOVEL_ID)).isEmpty();
        verify(commentRepository, never()).countByChapters(anyCollection());
    }

    @Test
    void answersMissingForAnUnknownNovel() {
        when(novelCatalog.requireNovel(NOVEL_ID)).thenThrow(new NovelNotFoundException(NOVEL_ID));

        assertThatThrownBy(() -> service.countsByNovel(NOVEL_ID)).isInstanceOf(NovelNotFoundException.class);
    }

    private static ChapterCommentCount count(long chapterId, long count) {
        return new ChapterCommentCount() {
            public Long getChapterId() {
                return chapterId;
            }

            public long getCount() {
                return count;
            }
        };
    }
}
