package com.novelrealm.module.passage.annotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;

@ExtendWith(OutputCaptureExtension.class)
class PassageHashValidatorTest {

    private static final long CHAPTER_ID = 4L;
    private static final String ONE = ChapterCatalogService.hashBlock("One");
    private static final String TWO = ChapterCatalogService.hashBlock("Two");
    private static final String THREE = ChapterCatalogService.hashBlock("Three");
    private static final String REWRITTEN = ChapterCatalogService.hashBlock("Two, as the site rewrote it");
    private static final Anchor OF_THE_TEXT = new Anchor(CHAPTER_ID, 1, TWO, ONE, THREE);

    private final PassageHashValidator validator = new PassageHashValidator(new PassageProperties(true, false));
    private final ChapterAnchors anchors = anchorsOf(validator);

    @Test
    void letsThroughTheAnchorOfTheText() {
        assertThatCode(() -> validator.compare(anchors, OF_THE_TEXT)).doesNotThrowAnyException();
        assertThat(validator.mismatches()).isZero();
        assertThat(validator.drifts()).isZero();
    }

    @Test
    void reportsAParagraphTheTextHoldsElsewhereAsDriftWithoutRefusingIt(CapturedOutput output) {
        Anchor shifted = new Anchor(CHAPTER_ID, 2, TWO, ONE, THREE);
        Anchor otherNext = new Anchor(CHAPTER_ID, 1, TWO, ONE, REWRITTEN);

        assertThatCode(() -> validator.compare(anchors, shifted)).doesNotThrowAnyException();
        validator.compare(anchors, otherNext);

        assertThat(validator.drifts()).isEqualTo(2);
        assertThat(validator.mismatches()).isZero();
        assertThat(output).contains("Passage anchor drift #1 on chapter 4 block 2: textHash, prevHash, nextHash")
                .contains("Passage anchor drift #2 on chapter 4 block 1: nextHash");
    }

    @Test
    void countsAParagraphTheTextHoldsNowhereAsAMismatchWithoutRefusingIt(CapturedOutput output) {
        Anchor rewritten = new Anchor(CHAPTER_ID, 1, REWRITTEN, ONE, THREE);

        assertThatCode(() -> validator.compare(anchors, rewritten)).doesNotThrowAnyException();

        assertThat(validator.mismatches()).isEqualTo(1);
        assertThat(validator.drifts()).isZero();
        assertThat(output).contains("Passage hash mismatch #1 on chapter 4 block 1: textHash");
    }

    @Test
    void comparesTheLastBlockAndTheRangeOfASelectionTheAppSent(CapturedOutput output) {
        Anchor first = new Anchor(CHAPTER_ID, 0, ONE, null, TWO);
        String theirRange = PassageAnchorService.rangeHash(List.of(ONE, REWRITTEN));

        validator.compareRange(anchors, first, 1, REWRITTEN, theirRange);
        validator.compareRange(anchors, first, 1, TWO, PassageAnchorService.rangeHash(List.of(ONE, TWO)));

        assertThat(validator.mismatches()).isEqualTo(2);
        assertThat(output).contains("Passage hash mismatch #1 on chapter 4 block 1: endTextHash")
                .contains("Passage hash mismatch #2 on chapter 4 block 0: rangeHash");
    }

    @Test
    void leavesAHashTheAppDidNotSendUncompared() {
        validator.compareRange(anchors, new Anchor(CHAPTER_ID, 0, ONE, null, TWO), 1, null, null);

        assertThat(validator.mismatches()).isZero();
        assertThat(validator.drifts()).isZero();
    }

    @Test
    void comparesNothingWhenTheCheckIsOff() {
        PassageHashValidator off = new PassageHashValidator(new PassageProperties(false, false));

        assertThatCode(() -> off.compare(anchorsOf(off), new Anchor(CHAPTER_ID, 1, REWRITTEN, null, null)))
                .doesNotThrowAnyException();
        assertThatCode(() -> off.compareText(CHAPTER_ID, 1, "quote", "text", "other text"))
                .doesNotThrowAnyException();
        assertThat(off.mismatches()).isZero();
        assertThat(off.drifts()).isZero();
    }

    @Test
    void onlyLogsATextThatDiffers(CapturedOutput output) {
        assertThatCode(() -> validator.compareText(CHAPTER_ID, 1, "quote", "text", "other text"))
                .doesNotThrowAnyException();
        validator.compareText(CHAPTER_ID, 2, "excerpt", "same", "same");

        assertThat(validator.mismatches()).isZero();
        assertThat(output).contains("Passage text difference #1 on chapter 4 block 1: quote")
                .doesNotContain("block 2: excerpt");
    }

    private static ChapterAnchors anchorsOf(PassageHashValidator validator) {
        ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("One\nTwo\nThree");

        return new PassageAnchorService(chapterCatalog, validator).anchorsOf(CHAPTER_ID);
    }
}
