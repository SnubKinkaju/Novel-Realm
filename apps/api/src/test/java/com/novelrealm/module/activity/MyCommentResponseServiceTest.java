package com.novelrealm.module.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.chapter.ChapterLookupService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.locator.LocatorServiceTest.FixedLocators;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;

class MyCommentResponseServiceTest {

    private static final long CHAPTER_ID = 4L;
    private static final long GONE_CHAPTER_ID = 5L;
    private static final long NOVEL_ID = 7L;

    private final ChapterLookupService chapterCatalog = mock(ChapterLookupService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final FixedLocators locators = new FixedLocators();
    private final MyCommentResponseService service =
            new MyCommentResponseService(chapterCatalog, novelCatalog, locators.service());

    @Test
    void leavesOutAMessageWhoseChapterIsGoneAndPlacesAChapterCommentOnNoPassage() {
        when(chapterCatalog.chaptersByIds(anyCollection()))
                .thenReturn(Map.of(CHAPTER_ID, new ChapterResponse(CHAPTER_ID, NOVEL_ID, NOVEL_ID, 3, "Chapter", "/c/1", java.time.Instant.EPOCH)));
        when(novelCatalog.novelsByIds(anyCollection())).thenReturn(Map.of(NOVEL_ID, new NovelResponse(NOVEL_ID, "Blades", "Author", null, Instant.EPOCH)));

        List<MyCommentResponse> responses = service.describe(List.of(chapterComment(1L, CHAPTER_ID),
                chapterComment(2L, GONE_CHAPTER_ID)));

        assertThat(responses).singleElement().satisfies(response -> {
            assertThat(response.id()).isEqualTo(1L);
            assertThat(response.novelTitle()).isEqualTo("Blades");
            assertThat(response.blockIndex()).isNull();
            assertThat(response.passageExcerpt()).isNull();
            assertThat(response.textHash()).isNull();
        });
    }

    @Test
    void quotesTheExcerptAndTheAnchorAPassageCommentKept() {
        when(chapterCatalog.chaptersByIds(anyCollection()))
                .thenReturn(Map.of(CHAPTER_ID,
                        new ChapterResponse(CHAPTER_ID, NOVEL_ID, NOVEL_ID, 3, "Chapter", "/c/1", Instant.EPOCH)));
        when(novelCatalog.novelsByIds(anyCollection())).thenReturn(Map.of(NOVEL_ID, new NovelResponse(NOVEL_ID, "Blades", "Author", null, Instant.EPOCH)));
        AuthoredCommentProjection kept = new AuthoredCommentProjection(MyCommentResponse.Kind.PASSAGE, 1L, "Text", null,
                null, false, false, CHAPTER_ID, 6, "0123456789abcdef", null, "fedcba9876543210", "The block",
                Instant.EPOCH);

        MyCommentResponse response = service.describe(List.of(kept)).getFirst();

        assertThat(response.blockIndex()).isEqualTo(6);
        assertThat(response.passageExcerpt()).isEqualTo("The block");
        assertThat(response.textHash()).isEqualTo("0123456789abcdef");
        assertThat(response.prevHash()).isNull();
        assertThat(response.nextHash()).isEqualTo("fedcba9876543210");
        assertThat(response.chapterTitle()).isEqualTo("Chapter");
    }

    @Test
    void locatesTheChaptersOfAPageAndTheirEditionsInOneLookup() {
        long otherChapter = 9L;
        long otherNovel = 8L;
        when(chapterCatalog.chaptersByIds(anyCollection())).thenReturn(Map.of(
                CHAPTER_ID, new ChapterResponse(CHAPTER_ID, NOVEL_ID, NOVEL_ID, 3, "Chapter", "/c/1", Instant.EPOCH),
                otherChapter, new ChapterResponse(otherChapter, otherNovel, otherNovel, 1, "First", "/c/1", Instant.EPOCH)));
        when(novelCatalog.novelsByIds(anyCollection())).thenReturn(Map.of(
                NOVEL_ID, new NovelResponse(NOVEL_ID, "Blades", "Author", null, Instant.EPOCH),
                otherNovel, new NovelResponse(otherNovel, "Tides", "Author", null, Instant.EPOCH)));
        var chapter = locators.chapter(CHAPTER_ID, NOVEL_ID, 70L);
        var other = locators.chapter(otherChapter, otherNovel, 80L);

        List<MyCommentResponse> responses = service.describe(List.of(chapterComment(1L, CHAPTER_ID),
                chapterComment(2L, otherChapter), chapterComment(3L, CHAPTER_ID)));

        assertThat(responses).extracting(MyCommentResponse::chapterRef).containsExactly(chapter, other, chapter);
        assertThat(responses).extracting(MyCommentResponse::novelRef).containsExactly(
                locators.editionOf(CHAPTER_ID), locators.editionOf(otherChapter), locators.editionOf(CHAPTER_ID));
        assertThat(locators.lookups()).isOne();
    }

    private static AuthoredCommentProjection chapterComment(long id, long chapterId) {
        return new AuthoredCommentProjection(MyCommentResponse.Kind.CHAPTER, id, "Text", null, null, false, false,
                chapterId, null, null, null, null, null, Instant.EPOCH);
    }
}
