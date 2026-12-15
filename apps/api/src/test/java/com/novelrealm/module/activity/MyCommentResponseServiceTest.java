package com.novelrealm.module.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;

class MyCommentResponseServiceTest {

    private static final long CHAPTER_ID = 4L;
    private static final long GONE_CHAPTER_ID = 5L;
    private static final long NOVEL_ID = 7L;

    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final MyCommentResponseService service = new MyCommentResponseService(chapterCatalog, novelCatalog);

    @Test
    void leavesOutAMessageWhoseChapterIsGoneAndLoadsNoTextForChapterComments() {
        when(chapterCatalog.chaptersByIds(anyCollection()))
                .thenReturn(Map.of(CHAPTER_ID, new ChapterResponse(CHAPTER_ID, NOVEL_ID, NOVEL_ID, 3, "Chapter", null, java.time.Instant.EPOCH)));
        when(novelCatalog.novelsByIds(anyCollection())).thenReturn(Map.of(NOVEL_ID, new NovelResponse(
                NOVEL_ID, "Blades", "Author", "Description", null, NovelStatus.ONGOING, Instant.EPOCH)));

        List<MyCommentResponse> responses = service.describe(List.of(chapterComment(1L, CHAPTER_ID),
                chapterComment(2L, GONE_CHAPTER_ID)));

        assertThat(responses).singleElement().satisfies(response -> {
            assertThat(response.id()).isEqualTo(1L);
            assertThat(response.novelTitle()).isEqualTo("Blades");
            assertThat(response.blockIndex()).isNull();
            assertThat(response.passageExcerpt()).isNull();
        });

        verify(chapterCatalog, never()).contentsByIds(anyCollection());
    }

    @Test
    void quotesTheExcerptAPassageCommentKeptWithoutReadingTheText() {
        when(chapterCatalog.chaptersByIds(anyCollection()))
                .thenReturn(Map.of(CHAPTER_ID,
                        new ChapterResponse(CHAPTER_ID, NOVEL_ID, NOVEL_ID, 3, "Chapter", null, Instant.EPOCH)));
        when(novelCatalog.novelsByIds(anyCollection())).thenReturn(Map.of(NOVEL_ID, new NovelResponse(
                NOVEL_ID, "Blades", "Author", "Description", null, NovelStatus.ONGOING, Instant.EPOCH)));
        AuthoredCommentProjection kept = new AuthoredCommentProjection(MyCommentResponse.Kind.PASSAGE, 1L, "Text", null,
                null, false, false, CHAPTER_ID, 6, "0123456789abcdef", null, "fedcba9876543210", "The block",
                Instant.EPOCH);

        MyCommentResponse response = service.describe(List.of(kept)).getFirst();

        assertThat(response.blockIndex()).isEqualTo(6);
        assertThat(response.passageExcerpt()).isEqualTo("The block");
        assertThat(response.textHash()).isEqualTo("0123456789abcdef");
        assertThat(response.prevHash()).isNull();
        assertThat(response.nextHash()).isEqualTo("fedcba9876543210");
        verify(chapterCatalog, never()).contentsByIds(anyCollection());
    }

    private static AuthoredCommentProjection chapterComment(long id, long chapterId) {
        return new AuthoredCommentProjection(MyCommentResponse.Kind.CHAPTER, id, "Text", null, null, false, false,
                chapterId, null, null, null, null, null, Instant.EPOCH);
    }
}
