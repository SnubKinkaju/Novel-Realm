package com.novelrealm.module.reading.stats;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.library.entry.LibraryEntryService;
import com.novelrealm.module.reading.favorite.ChapterFavoriteService;
import com.novelrealm.module.reading.progress.ChapterProgressService;

@Service
class UserStatsService {

    private final UserDirectoryService userDirectory;
    private final LibraryEntryService libraryEntryService;
    private final ChapterProgressService progressService;
    private final ChapterFavoriteService favoriteService;

    UserStatsService(
            UserDirectoryService userDirectory,
            LibraryEntryService libraryEntryService,
            ChapterProgressService progressService,
            ChapterFavoriteService favoriteService) {
        this.userDirectory = userDirectory;
        this.libraryEntryService = libraryEntryService;
        this.progressService = progressService;
        this.favoriteService = favoriteService;
    }

    @Transactional(readOnly = true)
    UserStatsResponse getStats(String email) {
        Long userId = userDirectory.requireIdByEmail(email);
        List<LocalDate> readingDays = progressService.readingDays(userId).stream().sorted().toList();

        return new UserStatsResponse(
                progressService.countReadChapters(userId),
                libraryEntryService.countFollowedNovels(userId),
                countCompletedNovels(userId),
                favoriteService.countFavorites(userId),
                readingDays.size(),
                currentStreak(readingDays, LocalDate.now(ZoneOffset.UTC)),
                longestStreak(readingDays));
    }

    /** The novels with chapters whose every chapter the reader has read. */
    private long countCompletedNovels(Long userId) {
        return progressService.summarize(userId).stream()
                .filter(summary -> summary.totalChapters() > 0
                        && summary.readChapters() >= summary.totalChapters())
                .count();
    }

    /**
     * The consecutive reading days up to today. A streak that reached yesterday still runs: the reader has the rest of
     * today to extend it.
     */
    private static long currentStreak(List<LocalDate> readingDays, LocalDate today) {
        Set<LocalDate> days = new HashSet<>(readingDays);
        LocalDate day = days.contains(today) ? today : today.minusDays(1);

        long streak = 0;

        while (days.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }

        return streak;
    }

    /** The longest run of consecutive days among the reading days, sorted in ascending order. */
    private static long longestStreak(List<LocalDate> readingDays) {
        long longest = 0;
        long current = 0;
        LocalDate previous = null;

        for (LocalDate day : readingDays) {
            boolean continues = previous != null && previous.plusDays(1).equals(day);
            current = continues ? current + 1 : 1;
            longest = Math.max(longest, current);
            previous = day;
        }

        return longest;
    }
}
