package com.novelrealm.module.passage.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.module.passage.quotecard.QuoteCardService;
import com.novelrealm.platform.web.ApiException;

class QuoteServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long CHAPTER_ID = 4L;
    private static final long NOVEL_ID = 7L;
    private static final ChapterResponse CHAPTER = new ChapterResponse(CHAPTER_ID, NOVEL_ID, 2, "The duel", java.time.Instant.EPOCH);
    private static final NovelResponse NOVEL = new NovelResponse(
            NOVEL_ID, "Blades", "Author", "Description", "https://covers/blades.png", NovelStatus.ONGOING,
            Instant.EPOCH);

    private final QuoteRepository quoteRepository = mock(QuoteRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final QuoteService service =
            new QuoteService(quoteRepository, chapterCatalog, novelCatalog, userDirectory, mock(QuoteCardService.class));

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        when(chapterCatalog.requireChapter(CHAPTER_ID)).thenReturn(CHAPTER);
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("Opening\nShe drew her blade.");
        when(novelCatalog.requireNovel(NOVEL_ID)).thenReturn(NOVEL);
        when(quoteRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void cutsTheQuoteOutOfTheChapterClampingTheSelectionToTheBlock() {
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);

        QuoteResponse response = service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(1, 4, 500, null)).quote();

        verify(quoteRepository).save(saved.capture());
        assertThat(saved.getValue().anchor())
                .isEqualTo(new Anchor(CHAPTER_ID, 1, ChapterCatalogService.hashBlock("She drew her blade.")));
        assertThat(saved.getValue().getEndOffset()).isEqualTo("She drew her blade.".length());
        assertThat(response.quotedText()).isEqualTo("drew her blade.");
        assertThat(response.novelTitle()).isEqualTo("Blades");
        assertThat(response.chapterNumber()).isEqualTo(2);
    }

    @Test
    void answersTheQuoteKeptAlreadyOverTheSameRangeWithoutAddingOne() {
        PassageAnnotationEntity kept = PassageAnnotationEntity.quote(READER_ID,
                new Anchor(CHAPTER_ID, 1, ChapterCatalogService.hashBlock("She drew her blade.")),
                new Quotation(4, 19, "drew her blade."));
        ReflectionTestUtils.setField(kept, "id", 9L);
        when(quoteRepository.findSameRange(new QuoteRepository.QuotedRange(READER_ID, CHAPTER_ID, 1, 4, 19)))
                .thenReturn(List.of(kept));

        QuoteService.QuoteCreation creation = service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(1, 4, 500, null));

        assertThat(creation.created()).isFalse();
        assertThat(creation.quote().id()).isEqualTo(9L);
        assertThat(creation.quote().quotedText()).isEqualTo("drew her blade.");
        verify(quoteRepository, never()).save(any());
    }

    @Test
    void keepsANewQuoteWhenOnlyTheEndingBlockDiffers() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A\nB two\nC");
        PassageAnnotationEntity single = PassageAnnotationEntity.quote(READER_ID,
                new Anchor(CHAPTER_ID, 0, ChapterCatalogService.hashBlock("A")), new Quotation(0, 1, "A"));
        when(quoteRepository.findSameRange(new QuoteRepository.QuotedRange(READER_ID, CHAPTER_ID, 0, 0, 1)))
                .thenReturn(List.of(single));

        assertThat(service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 0, 1, 2)).created()).isTrue();
    }

    @Test
    void refusesASelectionOfBlanksOnly() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A   B");

        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 1, 4, null)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.SELECTION_EMPTY);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
        verify(quoteRepository, never()).save(any());
    }

    @Test
    void refusesABlockOutsideTheChapter() {
        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(2, 0, 3, null)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    @Test
    void refusesAQuoteLongerThanTheLimit() {
        when(chapterCatalog.requireContent(CHAPTER_ID))
                .thenReturn("x".repeat(PassageAnnotationEntity.MAX_QUOTED_LENGTH + 1));

        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 0, 1_000, null)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.QUOTE_TOO_LONG);
                    assertThat(error.args()).isEqualTo(Map.of("max", 500));
                });
    }

    @Test
    void findsTheQuoteInTheCurrentTextOfItsChapter() {
        PassageAnnotationEntity quote = PassageAnnotationEntity.quote(READER_ID,
                new Anchor(CHAPTER_ID, 0, ChapterCatalogService.hashBlock("She drew her blade.")),
                new Quotation(0, 3, "She"));
        when(quoteRepository.findByIdAndUserIdAndKind(9L, READER_ID, PassageAnnotationKind.QUOTE))
                .thenReturn(Optional.of(quote));

        QuoteAnchorResponse anchor = service.resolveAnchor(EMAIL, 9L);

        assertThat(anchor).isEqualTo(new QuoteAnchorResponse(true, 1, CHAPTER_ID, NOVEL_ID));
    }

    @Test
    void freezesBothPartialEndsAndAllInteriorParagraphs() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("La nuit\n\n  Sur la mer  \nLe matin");

        QuoteResponse quote = service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 3, 2, 2)).quote();

        assertThat(quote.quotedText()).isEqualTo("nuit\n\nSur la mer\n\nLe");
    }

    @Test
    void rejectsAReversedOrMissingEndingBlock() {
        for (int end : new int[]{0, 2}) {
            assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(1, 0, 1, end)))
                    .isInstanceOfSatisfying(ApiException.class, error -> {
                        assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
                        assertThat(error.args()).isEqualTo(Map.of());
                    });
        }

        verify(quoteRepository, never()).save(any());
    }

    @Test
    void paragraphBreaksCountTowardsTheLimit() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("a".repeat(498) + "\nb");

        assertThat(service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 1, 1, 1)).quote().quotedText()).hasSize(500);
        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 0, 1, 1)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.QUOTE_TOO_LONG);
                    assertThat(error.args()).isEqualTo(Map.of("max", 500));
                });
    }

    @Test
    void boundaryOnlyParagraphsAreExcludedFromTheAnchor() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("One\nTwo\nThree");
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);

        QuoteResponse quote = service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 3, 0, 2)).quote();

        verify(quoteRepository).save(saved.capture());
        assertThat(quote.quotedText()).isEqualTo("Two");
        assertThat(saved.getValue().getBlockIndex()).isEqualTo(1);
        assertThat(saved.getValue().getQuoteSpan()).isNull();
    }

    @Test
    void acceptsWholeSupplementaryCharactersAndRejectsAnOffsetSplittingOne() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A🌙\nB");

        assertThat(service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 1, 1, 1)).quote().quotedText())
                .isEqualTo("🌙\n\nB");
        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 2, 1, 1)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.SELECTION_SPLITS_CHARACTER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    @Test
    void resolvesTheWholeSpanPastADuplicateOpeningAndWhitespaceChanges() {
        keepThreeBlocks();
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A\nOther\nC\nA\nB    two\nC");

        assertThat(service.resolveAnchor(EMAIL, 9L)).isEqualTo(new QuoteAnchorResponse(true, 3, CHAPTER_ID, NOVEL_ID));
    }

    @Test
    void losingTheMiddleOrEndOfThePassageKillsOnlyItsAnchor() {
        PassageAnnotationEntity saved = keepThreeBlocks();

        for (String revised : new String[]{"A\nEdited\nC", "A\nB two", "B two\nA\nC"}) {
            when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn(revised);
            assertThat(service.resolveAnchor(EMAIL, 9L))
                    .isEqualTo(new QuoteAnchorResponse(false, -1, CHAPTER_ID, NOVEL_ID));
        }

        assertThat(saved.getQuotedText()).isEqualTo("A\n\nB two\n\nC");
    }

    private PassageAnnotationEntity keepThreeBlocks() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A\nB two\nC");
        service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 0, 1, 2));

        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);
        verify(quoteRepository).save(saved.capture());
        when(quoteRepository.findByIdAndUserIdAndKind(9L, READER_ID, PassageAnnotationKind.QUOTE))
                .thenReturn(Optional.of(saved.getValue()));

        return saved.getValue();
    }

    @Test
    void answersMissingForTheQuoteOfAnotherReader() {
        when(quoteRepository.findByIdAndUserIdAndKind(9L, READER_ID, PassageAnnotationKind.QUOTE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(EMAIL, 9L))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.QUOTE_NOT_FOUND);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }
}
