package com.novelrealm.module.passage.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.quote.QuoteRepository.ChapterQuoteCountProjection;
import com.novelrealm.module.passage.quote.QuoteRepository.QuoteSearch;
import com.novelrealm.module.passage.quotecard.QuoteCardService;

class QuoteCollectionServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long NOVEL_ID = 7L;
    private static final long OTHER_NOVEL_ID = 8L;

    private final QuoteRepository quoteRepository = mock(QuoteRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final QuoteCollectionService service =
            new QuoteCollectionService(quoteRepository, chapterCatalog, novelCatalog, userDirectory,
                    mock(QuoteCardService.class));

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        when(chapterCatalog.chaptersByIds(anyCollection())).thenReturn(Map.of(
                1L, new ChapterResponse(1L, NOVEL_ID, NOVEL_ID, 1, "One", null, java.time.Instant.EPOCH),
                2L, new ChapterResponse(2L, NOVEL_ID, NOVEL_ID, 2, "Two", null, java.time.Instant.EPOCH),
                3L, new ChapterResponse(3L, OTHER_NOVEL_ID, OTHER_NOVEL_ID, 1, "Other", null, java.time.Instant.EPOCH)));
        when(novelCatalog.novelsByIds(anyCollection())).thenReturn(Map.of(
                NOVEL_ID, novel(NOVEL_ID, "Blades"), OTHER_NOVEL_ID, novel(OTHER_NOVEL_ID, "Seas")));
    }

    @Test
    void searchesTheQuotedTextWithTheWildcardsOfSqlEscapedTheOldestFirst() {
        PassageAnnotationEntity quote = PassageAnnotationEntity.quote(
                READER_ID, new Anchor(1L, 0, "hash", null, null), new Quotation(0, 4, "100%", null));
        ArgumentCaptor<QuoteSearch> search = ArgumentCaptor.forClass(QuoteSearch.class);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(quoteRepository.findQuotes(search.capture(), pageable.capture()))
                .thenAnswer(call -> new PageImpl<>(List.of(quote), call.getArgument(1), 1));

        Page<QuoteResponse> page = service.list(
                EMAIL, new QuoteListRequest(null, " 100%_! ", "OLDEST", 0, 0, QuoteListRequest.DEFAULT_PAGE_SIZE));

        assertThat(search.getValue().pattern()).isEqualTo("%100!%!_!!%");
        assertThat(search.getValue().since()).isEqualTo(Instant.EPOCH);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "createdAt", "id"));
        assertThat(pageable.getValue().getPageSize()).isEqualTo(QuoteListRequest.DEFAULT_PAGE_SIZE);
        assertThat(page.getContent()).singleElement().satisfies(response -> {
            assertThat(response.novelTitle()).isEqualTo("Blades");
            assertThat(response.chapterTitle()).isEqualTo("One");
        });
    }

    @Test
    void keepsTheQuotesOfTheChaptersOfTheNovelAsked() {
        when(chapterCatalog.chaptersOfNovel(NOVEL_ID)).thenReturn(List.of(
                new ChapterResponse(1L, NOVEL_ID, NOVEL_ID, 1, "One", null, java.time.Instant.EPOCH), new ChapterResponse(2L, NOVEL_ID, NOVEL_ID, 2, "Two", null, java.time.Instant.EPOCH)));
        ArgumentCaptor<QuoteSearch> search = ArgumentCaptor.forClass(QuoteSearch.class);
        when(quoteRepository.findQuotesInChapters(search.capture(), any())).thenReturn(Page.empty());

        service.list(EMAIL, new QuoteListRequest(NOVEL_ID, null, null, 7, 0, 20));

        assertThat(search.getValue().chapterIds()).containsExactly(1L, 2L);
        assertThat(search.getValue().pattern()).isEqualTo("%");
        assertThat(search.getValue().since()).isAfter(Instant.now().minusSeconds(8 * 24 * 3600));
    }

    @Test
    void answersAnEmptyPageForANovelWithoutChapters() {
        when(chapterCatalog.chaptersOfNovel(NOVEL_ID)).thenReturn(List.of());

        Page<QuoteResponse> page = service.list(EMAIL, new QuoteListRequest(NOVEL_ID, null, null, 0, 0, 20));

        assertThat(page.getTotalElements()).isZero();
        verify(quoteRepository, never()).findQuotesInChapters(any(), any());
    }

    @Test
    void addsTheCountsOfTheChaptersUpByNovelTheMostQuotedFirst() {
        when(quoteRepository.countQuotesByChapter(READER_ID))
                .thenReturn(List.of(count(1L, 1), count(3L, 2), count(2L, 2)));

        List<NovelQuoteCountResponse> counts = service.countsByNovel(EMAIL);

        assertThat(counts).containsExactly(
                new NovelQuoteCountResponse(NOVEL_ID, "Blades", 3),
                new NovelQuoteCountResponse(OTHER_NOVEL_ID, "Seas", 2));
    }

    private static NovelResponse novel(long id, String title) {
        return new NovelResponse(id, title, "Author", "Description", null, NovelStatus.ONGOING, Instant.EPOCH);
    }

    private static ChapterQuoteCountProjection count(long chapterId, long count) {
        return new ChapterQuoteCountProjection() {
            @Override
            public Long getChapterId() {
                return chapterId;
            }

            @Override
            public long getCount() {
                return count;
            }
        };
    }
}
