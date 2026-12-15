package com.novelrealm.module.passage.annotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.platform.web.ApiException;

class PassageAnchorServiceTest {

    private static final long CHAPTER_ID = 4L;
    private static final String CONTENT = "First line\n\n  Second line  \nSeparator\nThird line\nSeparator";
    private static final String FIRST = ChapterCatalogService.hashBlock("First line");
    private static final String SECOND = ChapterCatalogService.hashBlock("Second line");
    private static final String SEPARATOR = ChapterCatalogService.hashBlock("Separator");
    private static final String THIRD = ChapterCatalogService.hashBlock("Third line");
    private static final String REWRITTEN = ChapterCatalogService.hashBlock("Second line, rewritten");

    private final PassageHashValidator validator = new PassageHashValidator(new PassageProperties(true, false));
    private final ChapterAnchors anchors = anchorsOf(CONTENT, validator);

    @Test
    void anchorsTheBlockTheReaderPointsAtByItsTrimmedTextAndItsNeighbours() {
        Anchor anchor = anchors.requireAnchor(1);

        assertThat(anchor).isEqualTo(new Anchor(CHAPTER_ID, 1, SECOND, FIRST, SEPARATOR));
    }

    @Test
    void leavesTheMissingNeighbourOfTheFirstAndTheLastBlockOut() {
        assertThat(anchors.requireAnchor(0)).isEqualTo(new Anchor(CHAPTER_ID, 0, FIRST, null, SECOND));
        assertThat(anchors.requireAnchor(4)).isEqualTo(new Anchor(CHAPTER_ID, 4, SEPARATOR, THIRD, null));
        assertThat(anchorsOf("Alone", validator).requireAnchor(0))
                .isEqualTo(new Anchor(CHAPTER_ID, 0, ChapterCatalogService.hashBlock("Alone"), null, null));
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
    void anchorsWhatTheAppSentWhenItsHashesAreThoseOfTheText() {
        Anchor anchor = anchors.anchorFor(new AnchorRequest(1, SECOND, FIRST, SEPARATOR));

        assertThat(anchor).isEqualTo(new Anchor(CHAPTER_ID, 1, SECOND, FIRST, SEPARATOR));
        assertThat(validator.mismatches()).isZero();
    }

    @Test
    void computesTheHashesAnOlderAppLeavesOut() {
        assertThat(anchors.anchorFor(AnchorRequest.unhashed(3)))
                .isEqualTo(new Anchor(CHAPTER_ID, 3, THIRD, SEPARATOR, SEPARATOR));
    }

    @Test
    void keepsTheAnchorTheAppWroteOnTheTextOfItsSiteAndOnlyReportsWhatDiffers() {
        Anchor shifted = anchors.anchorFor(new AnchorRequest(2, SECOND, FIRST, SEPARATOR));
        Anchor rewritten = anchors.anchorFor(new AnchorRequest(1, REWRITTEN, FIRST, SEPARATOR));
        Anchor pastTheEnd = anchors.anchorFor(new AnchorRequest(9, REWRITTEN, SEPARATOR, null));

        anchors.compareWithText(shifted);
        anchors.compareWithText(rewritten);
        anchors.compareWithText(pastTheEnd);

        assertThat(shifted).isEqualTo(new Anchor(CHAPTER_ID, 2, SECOND, FIRST, SEPARATOR));
        assertThat(rewritten).isEqualTo(new Anchor(CHAPTER_ID, 1, REWRITTEN, FIRST, SEPARATOR));
        assertThat(pastTheEnd).isEqualTo(new Anchor(CHAPTER_ID, 9, REWRITTEN, SEPARATOR, null));
        assertThat(validator.drifts()).isEqualTo(1);
        assertThat(validator.mismatches()).isEqualTo(2);
    }

    @Test
    void keepsTheAnchorTheAppWroteWithoutComparingWhenTheCheckIsOff() {
        PassageHashValidator off = new PassageHashValidator(new PassageProperties(false, false));
        ChapterAnchors unchecked = anchorsOf(CONTENT, off);

        Anchor anchor = unchecked.anchorFor(new AnchorRequest(1, THIRD, null, null));
        unchecked.compareWithText(anchor);

        assertThat(anchor).isEqualTo(new Anchor(CHAPTER_ID, 1, THIRD, null, null));
        assertThat(off.mismatches()).isZero();
        assertThat(off.drifts()).isZero();
    }

    @Test
    void keepsTheExcerptOfTheTextWhenItHoldsTheAnchorWhateverTheAppSent() {
        assertThat(anchors.excerptFor(anchors.requireAnchor(1), null)).isEqualTo("Second line");
        assertThat(anchors.excerptFor(anchors.requireAnchor(1), "Something else")).isEqualTo("Second line");
    }

    @Test
    void keepsTheExcerptTheAppSentOfAnotherTextOrCutsItFromTheBlockTheTextHoldsElsewhere() {
        Anchor rewritten = new Anchor(CHAPTER_ID, 1, REWRITTEN, FIRST, SEPARATOR);
        Anchor shifted = new Anchor(CHAPTER_ID, 2, SECOND, FIRST, SEPARATOR);

        assertThat(anchors.excerptFor(rewritten, "  Second line, rewritten  ")).isEqualTo("Second line, rewritten");
        assertThat(anchors.excerptFor(shifted, null)).isEqualTo("Second line");
        assertThat(anchors.excerptFor(rewritten, null)).isNull();
    }

    @Test
    void comparesAsWrittenIndexIncludedTheAnchorsOfATextTheServerDoesNotHold() {
        Anchor displayed = new Anchor(CHAPTER_ID, 2, SECOND, FIRST, SEPARATOR);

        assertThat(anchors.holds(displayed)).isFalse();
        assertThat(anchors.standsOn(displayed, displayed)).isTrue();
        assertThat(anchors.standsOn(new Anchor(CHAPTER_ID, 1, SECOND, FIRST, SEPARATOR), displayed)).isFalse();
        assertThat(anchors.standsOn(new Anchor(CHAPTER_ID, 2, SECOND, null, SEPARATOR), displayed)).isFalse();
    }

    @Test
    void findsAPassageOverSeveralBlocksByItsWholeRange() {
        String range = PassageAnchorService.rangeHash(List.of(THIRD, SEPARATOR));
        PassageAnnotationEntity moved = quote(new Anchor(CHAPTER_ID, 0, THIRD, null, null), new QuoteSpan(1, range));
        PassageAnnotationEntity broken = quote(new Anchor(CHAPTER_ID, 0, THIRD, null, null),
                new QuoteSpan(1, PassageAnchorService.rangeHash(List.of(THIRD, FIRST))));

        assertThat(anchors.resolve(moved)).isEqualTo(3);
        assertThat(anchors.currentAnchorOf(moved)).contains(new Anchor(CHAPTER_ID, 3, THIRD, SEPARATOR, SEPARATOR));
        assertThat(anchors.resolve(broken)).isEqualTo(ChapterAnchors.DEAD);
        assertThat(anchors.currentAnchorOf(broken)).isEmpty();
    }

    @Test
    void cutsALongBlockToItsExcerptWithAnEllipsisWithoutSplittingACharacter() {
        String longBlock = "a".repeat(200);
        String moonAtTheCut = "a".repeat(148) + "🌙" + "a".repeat(10);

        assertThat(PassageAnchorService.excerptOf("  short  ")).isEqualTo("short");
        assertThat(PassageAnchorService.excerptOf("a".repeat(150))).hasSize(150);
        assertThat(PassageAnchorService.excerptOf(longBlock)).isEqualTo("a".repeat(149) + "…");
        assertThat(PassageAnchorService.excerptOf(moonAtTheCut)).isEqualTo("a".repeat(148) + "…");
    }

    @Test
    void movesAnAnchorWrittenAtAnotherIndexOntoItsBlock() {
        assertThat(anchors.resolve(0, THIRD)).isEqualTo(3);
        assertThat(anchors.resolve(0, ChapterCatalogService.hashBlock("Gone line"))).isEqualTo(ChapterAnchors.DEAD);
    }

    @Test
    void givesAStoredAnchorTheNeighboursOfTheBlockItStandsOnToday() {
        assertThat(anchors.currentAnchorOf(comment(0, THIRD)))
                .contains(new Anchor(CHAPTER_ID, 3, THIRD, SEPARATOR, SEPARATOR));
        assertThat(anchors.currentAnchorOf(comment(0, ChapterCatalogService.hashBlock("Gone line")))).isEmpty();
        assertThat(anchors.excerptAt(3)).isEqualTo("Third line");
    }

    @Test
    void tellsIdenticalBlocksApartByTheirStoredIndex() {
        assertThat(anchors.resolvesTo(2, SEPARATOR, 2)).isTrue();
        assertThat(anchors.resolvesTo(4, SEPARATOR, 2)).isFalse();
    }

    @Test
    void showsAStoredAnnotationOnTheBlockItStandsOnTodayAndNowhereOnceItIsGone() {
        ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn(CONTENT);
        PassageAnchorService service = new PassageAnchorService(chapterCatalog, validator);

        PassageAnnotationEntity moved = PassageAnnotationEntity.comment(
                8L, new Anchor(CHAPTER_ID, 0, THIRD, null, null), null, "Text");
        PassageAnnotationEntity gone = PassageAnnotationEntity.comment(
                8L, new Anchor(CHAPTER_ID, 0, ChapterCatalogService.hashBlock("Gone line"), null, null), null, "Text");

        assertThat(service.displayedIndexOf(moved)).contains(3);
        assertThat(service.displayedIndexOf(gone)).isEmpty();
    }

    @Test
    void takesTheAnchorAndTheExcerptTheAppSentOnAChapterTheServerHoldsNoTextOf() {
        ChapterAnchors siteOnly = anchorsOf("", validator);

        assertThat(siteOnly.hasText()).isFalse();
        assertThat(siteOnly.anchorFor(new AnchorRequest(7, THIRD, SEPARATOR, null)))
                .isEqualTo(new Anchor(CHAPTER_ID, 7, THIRD, SEPARATOR, null));
        Anchor written = new Anchor(CHAPTER_ID, 7, THIRD, SEPARATOR, null);
        assertThat(siteOnly.excerptFor(written, "  Third line  ")).isEqualTo("Third line");
        assertThat(siteOnly.excerptFor(written, " ")).isNull();
        assertThatThrownBy(() -> siteOnly.anchorFor(AnchorRequest.unhashed(7)))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER));
        assertThat(validator.mismatches()).isZero();
    }

    @Test
    void keepsAStoredAnchorWhereItWasWrittenOnAChapterTheServerHoldsNoTextOf() {
        ChapterAnchors siteOnly = anchorsOf("", validator);
        Anchor stored = new Anchor(CHAPTER_ID, 7, THIRD, SEPARATOR, null);

        assertThat(siteOnly.resolve(7, THIRD)).isEqualTo(7);
        assertThat(siteOnly.currentAnchorOf(comment(7, THIRD))).isEmpty();
        assertThat(siteOnly.standsOn(stored, stored)).isTrue();
        assertThat(siteOnly.standsOn(stored, new Anchor(CHAPTER_ID, 9, THIRD, SEPARATOR, null))).isFalse();
        assertThat(siteOnly.standsOn(stored, new Anchor(CHAPTER_ID, 7, THIRD, FIRST, null))).isFalse();
        assertThat(siteOnly.standsOn(stored, new Anchor(CHAPTER_ID, 7, SECOND, SEPARATOR, null))).isFalse();
        assertThat(anchors.standsOn(new Anchor(CHAPTER_ID, 0, THIRD, null, null),
                new Anchor(CHAPTER_ID, 3, THIRD, SEPARATOR, SEPARATOR))).isTrue();
    }

    private static PassageAnnotationEntity comment(int blockIndex, String textHash) {
        return PassageAnnotationEntity.comment(8L, new Anchor(CHAPTER_ID, blockIndex, textHash, null, null), null, "Text");
    }

    private static PassageAnnotationEntity quote(Anchor anchor, QuoteSpan span) {
        return PassageAnnotationEntity.quote(8L, anchor, new Quotation(0, 1, "Quoted", span));
    }

    private static ChapterAnchors anchorsOf(String content, PassageHashValidator validator) {
        ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn(content);

        return new PassageAnchorService(chapterCatalog, validator).anchorsOf(CHAPTER_ID);
    }
}
