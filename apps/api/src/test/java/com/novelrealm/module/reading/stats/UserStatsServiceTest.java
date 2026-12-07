package com.novelrealm.module.reading.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.library.entry.LibraryEntryService;
import com.novelrealm.module.reading.favorite.ChapterFavoriteService;
import com.novelrealm.module.reading.progress.ChapterProgressService;
import com.novelrealm.module.reading.progress.NovelProgressSummaryResponse;

class UserStatsServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long USER_ID = 3L;
    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final LibraryEntryService libraryEntryService = mock(LibraryEntryService.class);
    private final ChapterProgressService progressService = mock(ChapterProgressService.class);
    private final ChapterFavoriteService favoriteService = mock(ChapterFavoriteService.class);
    private final UserStatsService service =
            new UserStatsService(userDirectory, libraryEntryService, progressService, favoriteService);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(USER_ID);
    }

    @Test
    void gathersTheCountsOfTheReader() {
        when(progressService.countReadChapters(USER_ID)).thenReturn(12L);
        when(libraryEntryService.countFollowedNovels(USER_ID)).thenReturn(4L);
        when(favoriteService.countFavorites(USER_ID)).thenReturn(2L);
        when(progressService.summarize(USER_ID)).thenReturn(List.of(
                new NovelProgressSummaryResponse(1L, 10, 10),
                new NovelProgressSummaryResponse(2L, 10, 9),
                new NovelProgressSummaryResponse(3L, 0, 0)));

        UserStatsResponse stats = service.getStats(EMAIL);

        assertThat(stats.chaptersRead()).isEqualTo(12);
        assertThat(stats.novelsFollowed()).isEqualTo(4);
        assertThat(stats.chaptersFavorited()).isEqualTo(2);
        assertThat(stats.novelsCompleted()).isEqualTo(1);
    }

    @Test
    void keepsTheCurrentStreakRunningWhenTheReaderLastReadYesterday() {
        readOn(TODAY.minusDays(1), TODAY.minusDays(2), TODAY.minusDays(5));

        UserStatsResponse stats = service.getStats(EMAIL);

        assertThat(stats.currentStreak()).isEqualTo(2);
        assertThat(stats.readingDays()).isEqualTo(3);
    }

    @Test
    void breaksTheCurrentStreakAfterADayWithoutReading() {
        readOn(TODAY.minusDays(2), TODAY.minusDays(3));

        assertThat(service.getStats(EMAIL).currentStreak()).isZero();
    }

    @Test
    void findsTheLongestRunOfConsecutiveDays() {
        readOn(TODAY, TODAY.minusDays(10), TODAY.minusDays(11), TODAY.minusDays(12), TODAY.minusDays(20));

        UserStatsResponse stats = service.getStats(EMAIL);

        assertThat(stats.longestStreak()).isEqualTo(3);
        assertThat(stats.currentStreak()).isEqualTo(1);
    }

    private void readOn(LocalDate... days) {
        when(progressService.readingDays(USER_ID)).thenReturn(List.of(days));
    }
}
