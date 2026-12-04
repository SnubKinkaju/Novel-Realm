package com.novelrealm.module.reading.stats;

/**
 * The reading statistics of the profile. The reading days and the streaks come from the dates of
 * {@code chapter_progress}, which keeps one row per chapter dated by its latest activity: they are an approximation.
 */
record UserStatsResponse(
        long chaptersRead,
        long novelsFollowed,
        long novelsCompleted,
        long chaptersFavorited,
        long readingDays,
        long currentStreak,
        long longestStreak
) {}
