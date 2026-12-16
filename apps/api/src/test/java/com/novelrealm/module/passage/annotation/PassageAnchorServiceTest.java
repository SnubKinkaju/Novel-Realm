package com.novelrealm.module.passage.annotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.chapter.ChapterLookupService;
import com.novelrealm.module.catalog.chapter.ChapterNotFoundException;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.platform.web.ApiException;

class PassageAnchorServiceTest {

    private static final long CHAPTER_ID = 4L;
    private static final long UNKNOWN_CHAPTER_ID = 5L;
    private static final String FIRST = "0123456789abcdef";
    private static final String SECOND = "1123456789abcdef";
    private static final String THIRD = "2123456789abcdef";

    private final ChapterLookupService chapters = mock(ChapterLookupService.class);
    private final PassageAnchorService service = new PassageAnchorService(chapters);

    PassageAnchorServiceTest() {
        when(chapters.exists(CHAPTER_ID)).thenReturn(true);
        when(chapters.exists(UNKNOWN_CHAPTER_ID)).thenReturn(false);
    }

    @Test
    void takesTheAnchorTheAppWroteOnTheTextItReadsAtTheIndexItDisplays() {
        Anchor anchor = service.requireAnchor(CHAPTER_ID, new AnchorRequest(7, SECOND, FIRST, THIRD));

        assertThat(anchor).isEqualTo(new Anchor(CHAPTER_ID, 7, SECOND, FIRST, THIRD));
    }

    @Test
    void keepsTheMissingNeighbourOfTheFirstAndTheLastBlockOut() {
        assertThat(service.requireAnchor(CHAPTER_ID, new AnchorRequest(0, FIRST, null, SECOND)))
                .isEqualTo(new Anchor(CHAPTER_ID, 0, FIRST, null, SECOND));
        assertThat(service.requireAnchor(CHAPTER_ID, new AnchorRequest(9, THIRD, SECOND, null)))
                .isEqualTo(new Anchor(CHAPTER_ID, 9, THIRD, SECOND, null));
    }

    @Test
    void refusesAnAnchorWithoutTheHashOfItsBlockSinceTheServerHoldsNoTextToFindIt() {
        assertThatThrownBy(() -> service.requireAnchor(CHAPTER_ID, new AnchorRequest(3, null, null, null)))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER));
    }

    @Test
    void refusesAnAnchorOnAChapterThatDoesNotExist() {
        assertThatThrownBy(() -> service.requireAnchor(UNKNOWN_CHAPTER_ID, new AnchorRequest(0, FIRST, null, null)))
                .isInstanceOf(ChapterNotFoundException.class);
        assertThatThrownBy(() -> service.requireChapter(UNKNOWN_CHAPTER_ID))
                .isInstanceOf(ChapterNotFoundException.class);
        assertThatCode(() -> service.requireChapter(CHAPTER_ID)).doesNotThrowAnyException();
    }

    @Test
    void keepsTheExcerptTheAppSentTrimmedAndNoneForABlankOne() {
        assertThat(PassageAnchorService.excerptOf("  Second line  ")).isEqualTo("Second line");
        assertThat(PassageAnchorService.excerptOf(" ")).isNull();
        assertThat(PassageAnchorService.excerptOf(null)).isNull();
    }
}
