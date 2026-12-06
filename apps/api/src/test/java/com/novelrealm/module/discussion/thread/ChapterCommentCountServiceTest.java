package com.novelrealm.module.discussion.thread;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelNotFoundException;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository.ChapterCommentCount;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository;

class ChapterCommentCountServiceTest {

    private static final long NOVEL_ID = 7L;
    private static final long CHAPTER_ID = 1L;
    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    /** A member the reader blocked, whose messages the count leaves out. */
    private static final HiddenMembersProjection BLOCKED = new HiddenMembersProjection(Set.of(9L));

    private final ChapterCommentRepository commentRepository = mock(ChapterCommentRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final ChapterCommentCountService service =
            new ChapterCommentCountService(commentRepository, chapterCatalog, novelCatalog, userDirectory);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        when(userDirectory.hiddenFrom(READER_ID)).thenReturn(BLOCKED);
        when(userDirectory.hiddenFrom(null)).thenReturn(HiddenMembersProjection.none());
    }

    @Test
    void countsTheMessagesOfTheChaptersOfANovel() {
        when(chapterCatalog.chaptersOfNovel(NOVEL_ID)).thenReturn(List.of(
                new ChapterResponse(1L, NOVEL_ID, 1, "One", Instant.EPOCH),
                new ChapterResponse(2L, NOVEL_ID, 2, "Two", Instant.EPOCH)));
        when(commentRepository.countByChapters(List.of(1L, 2L), BLOCKED.asParameter()))
                .thenReturn(List.of(count(2L, 5)));

        assertThat(service.countsByNovel(EMAIL, NOVEL_ID)).isEqualTo(Map.of(2L, 5L));
    }

    @Test
    void countsTheMessagesOfAChapterWithoutTheMembersHiddenFromTheReader() {
        when(commentRepository.countByChapters(List.of(CHAPTER_ID), BLOCKED.asParameter()))
                .thenReturn(List.of(count(CHAPTER_ID, 4)));
        when(commentRepository.countByChapters(List.of(CHAPTER_ID), HiddenMembersProjection.none().asParameter()))
                .thenReturn(List.of(count(CHAPTER_ID, 6)));

        assertThat(service.count(EMAIL, CHAPTER_ID)).isEqualTo(4L);
        assertThat(service.count(null, CHAPTER_ID)).isEqualTo(6L);
    }

    @Test
    void countsZeroForAChapterWithoutMessage() {
        when(commentRepository.countByChapters(List.of(CHAPTER_ID), BLOCKED.asParameter())).thenReturn(List.of());

        assertThat(service.count(EMAIL, CHAPTER_ID)).isZero();
    }

    @Test
    void countsNothingForANovelWithoutChapters() {
        when(chapterCatalog.chaptersOfNovel(NOVEL_ID)).thenReturn(List.of());

        assertThat(service.countsByNovel(EMAIL, NOVEL_ID)).isEmpty();
        verify(commentRepository, never()).countByChapters(anyCollection(), anyCollection());
    }

    @Test
    void answersMissingForAnUnknownNovel() {
        when(novelCatalog.requireNovel(NOVEL_ID)).thenThrow(new NovelNotFoundException(NOVEL_ID));

        assertThatThrownBy(() -> service.countsByNovel(EMAIL, NOVEL_ID)).isInstanceOf(NovelNotFoundException.class);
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
