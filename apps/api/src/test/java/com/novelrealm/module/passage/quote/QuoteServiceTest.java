package com.novelrealm.module.passage.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.passage.annotation.InvalidPassageException;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;

class QuoteServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long CHAPTER_ID = 4L;
    private static final long NOVEL_ID = 7L;
    private static final ChapterResponse CHAPTER = new ChapterResponse(CHAPTER_ID, NOVEL_ID, 2, "The duel");
    private static final NovelResponse NOVEL = new NovelResponse(
            NOVEL_ID, "Blades", "Author", "Description", "https://covers/blades.png", NovelStatus.ONGOING,
            Instant.EPOCH);

    private final QuoteRepository quoteRepository = mock(QuoteRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final QuoteService service = new QuoteService(quoteRepository, chapterCatalog, novelCatalog, userDirectory);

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

        QuoteResponse response = service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(1, 4, 500));

        verify(quoteRepository).save(saved.capture());
        assertThat(saved.getValue().anchor())
                .isEqualTo(new Anchor(CHAPTER_ID, 1, ChapterCatalogService.hashBlock("She drew her blade.")));
        assertThat(saved.getValue().getEndOffset()).isEqualTo("She drew her blade.".length());
        assertThat(response.quotedText()).isEqualTo("drew her blade.");
        assertThat(response.novelTitle()).isEqualTo("Blades");
        assertThat(response.chapterNumber()).isEqualTo(2);
    }

    @Test
    void refusesASelectionOfBlanksOnly() {
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("A   B");

        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 1, 4)))
                .isInstanceOf(InvalidPassageException.class)
                .hasMessage("La sélection est vide");
        verify(quoteRepository, never()).save(any());
    }

    @Test
    void refusesABlockOutsideTheChapter() {
        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(2, 0, 3)))
                .isInstanceOf(InvalidPassageException.class)
                .hasMessage("Ce passage n'existe pas dans ce chapitre");
    }

    @Test
    void refusesAQuoteLongerThanTheLimit() {
        when(chapterCatalog.requireContent(CHAPTER_ID))
                .thenReturn("x".repeat(PassageAnnotationEntity.MAX_QUOTED_LENGTH + 1));

        assertThatThrownBy(() -> service.create(EMAIL, CHAPTER_ID, new CreateQuoteRequest(0, 0, 1_000)))
                .isInstanceOf(InvalidPassageException.class)
                .hasMessage("Une citation ne peut pas dépasser 500 caractères");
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
    void answersMissingForTheQuoteOfAnotherReader() {
        when(quoteRepository.findByIdAndUserIdAndKind(9L, READER_ID, PassageAnnotationKind.QUOTE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(EMAIL, 9L))
                .isInstanceOf(QuoteNotFoundException.class)
                .hasMessage("Citation introuvable (id 9)");
    }
}
