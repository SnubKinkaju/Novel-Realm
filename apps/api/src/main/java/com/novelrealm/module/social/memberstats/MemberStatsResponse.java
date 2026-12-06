package com.novelrealm.module.social.memberstats;

import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * The reading of a member over a period, for the stats of their profile. A chapter counts once, at its latest reading:
 * {@code chapter_progress} keeps one row per chapter, not a log. The streaks, the calendar and the hours are the
 * member's own: they are null for everyone else.
 */
public record MemberStatsResponse(
        StatsPeriod period,
        @Nullable Integer year,
        long chaptersRead,
        long novelsCompleted,
        long readingDays,
        @Nullable Long currentStreak,
        @Nullable Long longestStreak,
        List<StatsMonthResponse> months,
        @Nullable List<StatsDayResponse> days,
        @Nullable List<Long> hours,
        List<StatsGenreResponse> genres,
        List<StatsNovelResponse> topNovels
) {

    public enum StatsPeriod { YEAR, ALL }

    /** {@code month} is the year and month, {@code 2026-03}. */
    public record StatsMonthResponse(String month, long chapters) {}

    public record StatsDayResponse(LocalDate date, long chapters) {}

    public record StatsGenreResponse(long genreId, String name, long chapters) {}

    public record StatsNovelResponse(long novelId, String title, @Nullable String coverImageUrl, long chapters) {}
}
