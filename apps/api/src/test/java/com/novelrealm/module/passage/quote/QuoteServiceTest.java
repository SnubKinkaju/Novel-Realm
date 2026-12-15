package com.novelrealm.module.passage.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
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
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.module.passage.annotation.PassageHashValidator;
import com.novelrealm.module.passage.annotation.PassageProperties;
import com.novelrealm.module.passage.quotecard.QuoteCardService;
import com.novelrealm.platform.web.ApiException;

class QuoteServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long CHAPTER_ID = 4L;
    private static final long NOVEL_ID = 7L;
    private static final ChapterResponse CHAPTER = new ChapterResponse(CHAPTER_ID, NOVEL_ID, NOVEL_ID, 2, "The duel", null, java.time.Instant.EPOCH);
    private static final NovelResponse NOVEL = new NovelResponse(
            NOVEL_ID, "Blades", "Author", "Description", "https://covers/blades.png", NovelStatus.ONGOING,
            Instant.EPOCH);

    private final QuoteRepository quoteRepository = mock(QuoteRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final PassageHashValidator hashValidator = new PassageHashValidator(new PassageProperties(true, false));
    private final QuoteService service = new QuoteService(quoteRepository, chapterCatalog, novelCatalog, userDirectory,
            mock(QuoteCardService.class), new PassageAnchorService(chapterCatalog, hashValidator), hashValidator);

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

        QuoteResponse response = service.create(EMAIL, CHAPTER_ID, selection(1, 4, 500, null)).quote();

        verify(quoteRepository).save(saved.capture());
        assertThat(saved.getValue().anchor())
                .isEqualTo(new Anchor(CHAPTER_ID, 1, ChapterCatalogService.hashBlock("She drew her blade."),
                        ChapterCatalogService.hashBlock("Opening"), null));
        assertThat(saved.getValue().getEndOffset()).isEqualTo("She drew her blade.".length());
        assertThat(response.quotedText()).isEqualTo("drew her blade.");
        assertThat(response.novelTitle()).isEqualTo("Blades");
        assertThat(response.chapterNumber()).isEqualTo(2);
    }

    @Test
    void answersTheQuoteKeptAlreadyOverTheSameRangeWithoutAddingOne() {
        PassageAnnotationEntity kept = PassageAnnotationEntity.quote(READER_ID,
                new Anchor(CHAPTER_ID, 1, ChapterCatalogService.hashBlock("She drew her blade."), null, null),
                new Quotation(4, 19, "drew her blade.", null));
        ReflectionTestUtils.setField(kept, "id", 9L);
        when(quoteRepository.findSameRange(new QuoteRepository.QuotedRange(READER_ID, CHAPTER_ID, 1, 4, 19)))
                .thenReturn(List.of(kept));

        QuoteService.QuoteCreation creation = service.create(EMAIL, CHAPTER_ID, selection(1, 4, 500, null));

        assertThat(creation.created()).isFalse();
        assertThat(creation.quote().id()).isEqualTo(9L);
        assertThat(creation.quote().quotedText()).isEqualTo("drew her blade.");
        verify(quoteRepository, never()).save(any());
    }

    @Test
    void keepsANewQuoteWhenOnlyTheEndingBlockDiffers() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A\nB two\nC");
        PassageAnnotationEntity single = PassageAnnotationEntity.quote(READER_ID,
                new Anchor(CHAPTER_ID, 0, ChapterCatalogService.hashBlock("A"), null, null), new Quotation(0, 1, "A", null));
        when(quoteRepository.findSameRange(new QuoteRepository.QuotedRange(READER_ID, CHAPTER_ID, 0, 0, 1)))
                .thenReturn(List.of(single));

        assertThat(service.create(EMAIL, CHAPTER_ID, selection(0, 0, 1, 2)).created()).isTrue();
    }

    @Test
    void refusesASelectionOfBlanksOnly() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A   B");

        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, selection(0, 1, 4, null)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.SELECTION_EMPTY);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
        verify(quoteRepository, never()).save(any());
    }

    @Test
    void refusesABlockOutsideTheChapter() {
        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, selection(2, 0, 3, null)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    @Test
    void refusesAQuoteLongerThanTheLimit() {
        when(chapterCatalog.requireContent(CHAPTER_ID))
                .thenReturn("x".repeat(PassageAnnotationEntity.MAX_QUOTED_LENGTH + 1));

        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, selection(0, 0, 1_000, null)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.QUOTE_TOO_LONG);
                    assertThat(error.args()).isEqualTo(Map.of("max", 500));
                });
    }

    @Test
    void findsTheQuoteInTheCurrentTextOfItsChapter() {
        PassageAnnotationEntity quote = PassageAnnotationEntity.quote(READER_ID,
                new Anchor(CHAPTER_ID, 0, ChapterCatalogService.hashBlock("She drew her blade."), null, null),
                new Quotation(0, 3, "She", null));
        when(quoteRepository.findByIdAndUserIdAndKind(9L, READER_ID, PassageAnnotationKind.QUOTE))
                .thenReturn(Optional.of(quote));

        QuoteAnchorResponse anchor = service.resolveAnchor(EMAIL, 9L);

        assertThat(anchor).isEqualTo(new QuoteAnchorResponse(true, 1, CHAPTER_ID, NOVEL_ID,
                ChapterCatalogService.hashBlock("She drew her blade."), null, null, 1, null));
    }

    @Test
    void freezesBothPartialEndsAndAllInteriorParagraphs() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("La nuit\n\n  Sur la mer  \nLe matin");

        QuoteResponse quote = service.create(EMAIL, CHAPTER_ID, selection(0, 3, 2, 2)).quote();

        assertThat(quote.quotedText()).isEqualTo("nuit\n\nSur la mer\n\nLe");
    }

    @Test
    void rejectsAReversedOrMissingEndingBlock() {
        for (int end : new int[]{0, 2}) {
            assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, selection(1, 0, 1, end)))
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

        assertThat(service.create(EMAIL, CHAPTER_ID, selection(0, 1, 1, 1)).quote().quotedText()).hasSize(500);
        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, selection(0, 0, 1, 1)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.QUOTE_TOO_LONG);
                    assertThat(error.args()).isEqualTo(Map.of("max", 500));
                });
    }

    @Test
    void boundaryOnlyParagraphsAreExcludedFromTheAnchor() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("One\nTwo\nThree");
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);

        QuoteResponse quote = service.create(EMAIL, CHAPTER_ID, selection(0, 3, 0, 2)).quote();

        verify(quoteRepository).save(saved.capture());
        assertThat(quote.quotedText()).isEqualTo("Two");
        assertThat(saved.getValue().getBlockIndex()).isEqualTo(1);
        assertThat(saved.getValue().getQuoteSpan()).isNull();
    }

    @Test
    void acceptsWholeSupplementaryCharactersAndRejectsAnOffsetSplittingOne() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A🌙\nB");

        assertThat(service.create(EMAIL, CHAPTER_ID, selection(0, 1, 1, 1)).quote().quotedText())
                .isEqualTo("🌙\n\nB");
        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, selection(0, 2, 1, 1)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.SELECTION_SPLITS_CHARACTER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    @Test
    void resolvesTheWholeSpanPastADuplicateOpeningAndWhitespaceChanges() {
        keepThreeBlocks();
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A\nOther\nC\nA\nB    two\nC");

        assertThat(service.resolveAnchor(EMAIL, 9L)).isEqualTo(threeBlocks(true, 3));
    }

    @Test
    void losingTheMiddleOrEndOfThePassageKillsOnlyItsAnchor() {
        PassageAnnotationEntity saved = keepThreeBlocks();

        for (String revised : new String[]{"A\nEdited\nC", "A\nB two", "B two\nA\nC"}) {
            when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn(revised);
            assertThat(service.resolveAnchor(EMAIL, 9L)).isEqualTo(threeBlocks(false, -1));
        }

        assertThat(saved.getQuotedText()).isEqualTo("A\n\nB two\n\nC");
    }

    @Test
    void keepsTheSelectionOfAnAppThatHashesItsBlocksWithTheTextOfTheChapter() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A\nB two\nC");
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);
        CreateQuoteRequest hashed = new CreateQuoteRequest(0, 0, 1, 2, "A\n\nB two\n\nC (as the app saw it)",
                hash("A"), null, hash("B two"), hash("C"), rangeOf("A", "B two", "C"));

        assertThat(service.create(EMAIL, CHAPTER_ID, hashed).quote().quotedText()).isEqualTo("A\n\nB two\n\nC");

        verify(quoteRepository).save(saved.capture());
        assertThat(saved.getValue().anchor()).isEqualTo(new Anchor(CHAPTER_ID, 0, hash("A"), null, hash("B two")));
        assertThat(saved.getValue().getQuoteSpan()).isNotNull()
                .satisfies(span -> assertThat(span.hash()).isEqualTo(rangeOf("A", "B two", "C")));
        assertThat(hashValidator.mismatches()).isZero();
    }

    @Test
    void keepsTheSelectionTheAppSentWhenItsLastBlockOrRangeDiffersFromTheText() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A\nB two\nC");
        CreateQuoteRequest otherEnd = new CreateQuoteRequest(0, 0, 1, 2, "A\n\nB two\n\nD",
                hash("A"), null, hash("B two"), hash("D"), rangeOf("A", "B two", "D"));
        CreateQuoteRequest movedRange = new CreateQuoteRequest(0, 0, 1, 1, "A\n\nB two",
                hash("A"), null, hash("B two"), hash("B two"), rangeOf("A", "C"));
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);

        for (CreateQuoteRequest request : List.of(otherEnd, movedRange)) {
            assertThat(service.create(EMAIL, CHAPTER_ID, request).quote().quotedText()).isEqualTo(request.text());
        }

        verify(quoteRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues().getFirst().getQuoteSpan())
                .isEqualTo(new QuoteSpan(2, rangeOf("A", "B two", "D")));
        assertThat(hashValidator.mismatches()).isEqualTo(3);
    }

    @Test
    void keepsTheSelectionTheAppSentOnAChapterTheSiteMovedAndReportsItAsDrift() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("Note\nA\nB two\nC");
        CreateQuoteRequest shifted = new CreateQuoteRequest(0, 0, 1, 1, "A\n\nB two",
                hash("A"), null, hash("B two"), hash("B two"), rangeOf("A", "B two"));
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);

        service.create(EMAIL, CHAPTER_ID, shifted);

        verify(quoteRepository).save(saved.capture());
        assertThat(saved.getValue().anchor()).isEqualTo(new Anchor(CHAPTER_ID, 0, hash("A"), null, hash("B two")));
        assertThat(saved.getValue().getQuotedText()).isEqualTo("A\n\nB two");
        assertThat(hashValidator.mismatches()).isZero();
        assertThat(hashValidator.drifts()).isEqualTo(3);
    }

    @Test
    void refusesATextSentWithControlCharacters() {
        CreateQuoteRequest withNul = new CreateQuoteRequest(1, 0, 3, null, "She\u0000", null, null, null, null, null);

        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, withNul))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.QUOTE_TEXT_INVALID));
        verify(quoteRepository, never()).save(any());
    }

    private static CreateQuoteRequest selection(
            int blockIndex, int startOffset, int endOffset, @Nullable Integer endBlock) {
        return new CreateQuoteRequest(blockIndex, startOffset, endOffset, endBlock, null, null, null, null, null, null);
    }

    private static String hash(String block) {
        return ChapterCatalogService.hashBlock(block);
    }

    private static String rangeOf(String... blocks) {
        return PassageAnchorService.rangeHash(QuoteSelectionValidator.blockHashes(List.of(blocks)));
    }

    private static QuoteAnchorResponse threeBlocks(boolean alive, int blockIndex) {
        return new QuoteAnchorResponse(alive, blockIndex, CHAPTER_ID, NOVEL_ID, hash("A"), null, hash("B two"), 3,
                rangeOf("A", "B two", "C"));
    }

    private PassageAnnotationEntity keepThreeBlocks() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A\nB two\nC");
        service.create(EMAIL, CHAPTER_ID, selection(0, 0, 1, 2));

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
