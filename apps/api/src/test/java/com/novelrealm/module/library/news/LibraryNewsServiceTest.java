package com.novelrealm.module.library.news;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionNewsProjection;
import com.novelrealm.module.catalog.edition.EditionNewsProjection.NewChapter;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.library.entry.LibraryEntryService;
import com.novelrealm.module.library.news.LibraryEditionRepository.Followed;
import com.novelrealm.module.library.news.LibraryNewsRequest.HeldEditionRequest;
import com.novelrealm.module.library.news.LibraryNewsResponse.EditionNewsResponse;
import com.novelrealm.module.library.news.LibraryNewsResponse.NewChapterResponse;

class LibraryNewsServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long MEMBER_ID = 3L;
    private static final SourceFreshnessProjection FRESHNESS =
            new SourceFreshnessProjection(1206, new BigDecimal("1206.00"), null);

    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final LibraryEntryService libraryEntries = mock(LibraryEntryService.class);
    private final EditionChapterService editionChapters = mock(EditionChapterService.class);
    private final LibraryEditionRepository libraryEditions = mock(LibraryEditionRepository.class);
    private final EditionService editions = mock(EditionService.class);
    private final LibraryNewsService service =
            new LibraryNewsService(userDirectory, libraryEntries, editionChapters, libraryEditions, editions);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(MEMBER_ID);
    }

    @Test
    void asksOnlyForTheEditionsOfTheLibraryInTheOrderOfTheRequestTheFirstMentionOfEachWinning() {
        when(libraryEntries.editionIdsInLibraryAmong(eq(MEMBER_ID), any())).thenReturn(List.of(11L, 10L));
        when(editionChapters.newsOf(eq(MEMBER_ID), any(), anyInt())).thenReturn(List.of());

        service.check(EMAIL, new LibraryNewsRequest(List.of(new HeldEditionRequest(10L, 5),
                new HeldEditionRequest(12L, 3), new HeldEditionRequest(11L, null), new HeldEditionRequest(10L, 7))));

        verify(editionChapters).newsOf(eq(MEMBER_ID), argThat(asked -> List.copyOf(asked.entrySet())
                .equals(List.of(Map.entry(10L, 5), Map.entry(11L, Integer.MIN_VALUE)))),
                eq(LibraryNewsService.MAX_NEW_CHAPTERS));
    }

    @Test
    void anEditionCheckedAtItsSourceWithinTheHourIsRecentlyCheckedAndAnOlderOrUncheckedOneIsNot() {
        Instant now = Instant.now();
        when(libraryEntries.editionIdsInLibraryAmong(eq(MEMBER_ID), any())).thenReturn(List.of(1L, 2L, 3L));
        when(editionChapters.newsOf(eq(MEMBER_ID), any(), anyInt())).thenReturn(List.of(
                news(1L, now.minus(Duration.ofMinutes(10))), news(2L, now.minus(Duration.ofHours(2))), news(3L, null)));

        LibraryNewsResponse answer = service.check(EMAIL, new LibraryNewsRequest(List.of(
                new HeldEditionRequest(1L, 1), new HeldEditionRequest(2L, 1), new HeldEditionRequest(3L, 1))));

        assertThat(answer.recheckAfterSeconds()).isEqualTo(Duration.ofHours(1).toSeconds());
        assertThat(answer.editions()).extracting(EditionNewsResponse::editionId, EditionNewsResponse::recentlyChecked)
                .containsExactly(tuple(1L, true), tuple(2L, false), tuple(3L, false));
    }

    @Test
    void answersTheChaptersAndWhatTheSourceShowedOfEachEdition() {
        Instant published = Instant.parse("2026-12-14T08:00:00Z");
        when(libraryEntries.editionIdsInLibraryAmong(eq(MEMBER_ID), any())).thenReturn(List.of(12L));
        when(editionChapters.newsOf(eq(MEMBER_ID), any(), anyInt())).thenReturn(List.of(new EditionNewsProjection(
                12L, FRESHNESS, null,
                List.of(new NewChapter(40L, 1205, new BigDecimal("1205.50"), "Return", "/n/1205-5", published)),
                true)));

        EditionNewsResponse edition = service.check(EMAIL,
                new LibraryNewsRequest(List.of(new HeldEditionRequest(12L, 1204)))).editions().getFirst();

        assertThat(edition.chapterCount()).isEqualTo(1206);
        assertThat(edition.latestNumber()).isEqualByComparingTo("1206");
        assertThat(edition.truncated()).isTrue();
        assertThat(edition.newChapters()).containsExactly(
                new NewChapterResponse(40L, 1205, new BigDecimal("1205.50"), "Return", "/n/1205-5", published));
    }

    @Test
    void answersTheLibraryByTitleWithTheEditionOfEachNovelAndLeavesOutAnEditionGoneMeanwhile() {
        EditionResponse edition = new EditionResponse(21L, 7L, "romans", "/saga", "fr", 12, null);
        when(libraryEditions.followedBy(MEMBER_ID)).thenReturn(List.of(
                new Followed(7L, 21L, "Saga", NovelStatus.ONGOING, List.of(4L), 12, 5, 12),
                new Followed(8L, 22L, "Gone", NovelStatus.COMPLETED, List.of(), 0, 0, null)));
        when(editions.editionsByIds(List.of(21L, 22L))).thenReturn(Map.of(21L, edition));

        List<LibraryEditionResponse> library = service.editions(EMAIL);

        assertThat(library).containsExactly(
                new LibraryEditionResponse(7L, "Saga", NovelStatus.ONGOING, List.of(4L), 12, 5, 12, edition));
    }

    private static EditionNewsProjection news(long editionId, @Nullable Instant lastCheckedAt) {
        return new EditionNewsProjection(editionId, FRESHNESS, lastCheckedAt, List.of(), false);
    }
}
