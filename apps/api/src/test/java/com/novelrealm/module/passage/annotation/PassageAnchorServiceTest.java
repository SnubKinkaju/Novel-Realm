package com.novelrealm.module.passage.annotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.platform.web.ApiException;

class PassageAnchorServiceTest {

    private static final long CHAPTER_ID = 4L;
    private static final String CONTENT = "First line\n\n  Second line  \nSeparator\nThird line\nSeparator";

    private final ChapterAnchors anchors = anchorsOf(CONTENT);

    @Test
    void anchorsTheBlockTheReaderPointsAtByItsTrimmedText() {
        Anchor anchor = anchors.requireAnchor(1);

        assertThat(anchor).isEqualTo(new Anchor(CHAPTER_ID, 1, ChapterCatalogService.hashBlock("Second line")));
    }

    @Test
    void refusesABlockOutsideTheChapter() {
        assertThatThrownBy(() -> anchors.requireAnchor(5))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
        assertThatThrownBy(() -> anchors.requireAnchor(-1))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    @Test
    void movesAnAnchorWrittenAtAnotherIndexOntoItsBlock() {
        assertThat(anchors.resolve(0, ChapterCatalogService.hashBlock("Third line"))).isEqualTo(3);
        assertThat(anchors.resolve(0, ChapterCatalogService.hashBlock("Gone line"))).isEqualTo(ChapterAnchors.DEAD);
    }

    @Test
    void tellsIdenticalBlocksApartByTheirStoredIndex() {
        String separator = ChapterCatalogService.hashBlock("Separator");

        assertThat(anchors.resolvesTo(2, separator, 2)).isTrue();
        assertThat(anchors.resolvesTo(4, separator, 2)).isFalse();
    }

    @Test
    void showsAStoredAnnotationOnTheBlockItStandsOnTodayAndNowhereOnceItIsGone() {
        ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn(CONTENT);
        PassageAnchorService service = new PassageAnchorService(chapterCatalog);

        PassageAnnotationEntity moved = PassageAnnotationEntity.comment(
                8L, new Anchor(CHAPTER_ID, 0, ChapterCatalogService.hashBlock("Third line")), null, "Text");
        PassageAnnotationEntity gone = PassageAnnotationEntity.comment(
                8L, new Anchor(CHAPTER_ID, 0, ChapterCatalogService.hashBlock("Gone line")), null, "Text");

        assertThat(service.displayedIndexOf(moved)).contains(3);
        assertThat(service.displayedIndexOf(gone)).isEmpty();
    }

    private static ChapterAnchors anchorsOf(String content) {
        ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn(content);

        return new PassageAnchorService(chapterCatalog).anchorsOf(CHAPTER_ID);
    }
}
