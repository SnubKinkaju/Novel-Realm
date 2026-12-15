package com.novelrealm.module.social.memberstats;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.social.memberstats.MemberStatsService.Genre;
import com.novelrealm.module.social.memberstats.MemberStatsService.Library;
import com.novelrealm.module.social.memberstats.MemberStatsService.Novel;
import com.novelrealm.module.social.memberstats.MemberStatsService.Reading;
import com.novelrealm.module.social.memberstats.MemberStatsService.Scope;
import com.novelrealm.module.social.memberstats.MemberStatsResponse.StatsPeriod;

class MemberStatsServiceTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);
    private static final Genre FANTASY = new Genre(1, "Fantasy");
    private static final Genre ROMANCE = new Genre(2, "Romance");
    private static final Library LIBRARY = new Library(
            Map.of(10L, new Novel("Short", null, true), 20L, new Novel("Long", "/long.jpg", false)),
            Map.of(10L, List.of(FANTASY), 20L, List.of(FANTASY, ROMANCE)));
    private static final List<Reading> READINGS = List.of(
            new Reading(10, Instant.parse("2026-12-04T22:30:00Z")),
            new Reading(10, Instant.parse("2026-12-05T08:00:00Z")),
            new Reading(20, Instant.parse("2026-03-10T12:00:00Z")),
            new Reading(20, Instant.parse("2025-11-02T12:00:00Z")));

    @Test
    void theYearCountsOnlyItsReadingsInTheZoneOfTheViewer() {
        var stats = MemberStatsService.compute(READINGS, LIBRARY, new Scope(StatsPeriod.YEAR, PARIS, TODAY, true));

        assertThat(stats.year()).isEqualTo(2026);
        assertThat(stats.chaptersRead()).isEqualTo(3);
        assertThat(stats.novelsCompleted()).isEqualTo(1);
        assertThat(stats.readingDays()).isEqualTo(3);
        assertThat(stats.currentStreak()).isEqualTo(2);
        assertThat(stats.months()).hasSize(12);
        assertThat(stats.months().get(2).month()).isEqualTo("2026-03");
        assertThat(stats.months().get(11).chapters()).isEqualTo(2);
        assertThat(Objects.requireNonNull(stats.hours()).get(23)).isEqualTo(1);
        assertThat(stats.days()).hasSize(182).last().satisfies(day -> assertThat(day.chapters()).isEqualTo(1));
        assertThat(stats.genres()).extracting(genre -> genre.name() + "=" + genre.chapters())
                .containsExactly("Fantasy=3", "Romance=1");
        assertThat(stats.topNovels()).extracting(novel -> novel.title()).containsExactly("Short", "Long");
    }

    @Test
    void theWholeHistoryShowsTheLastTwelveMonthsAndHidesTheOwnerFiguresFromOthers() {
        var stats = MemberStatsService.compute(READINGS, LIBRARY, new Scope(StatsPeriod.ALL, PARIS, TODAY, false));

        assertThat(stats.year()).isNull();
        assertThat(stats.chaptersRead()).isEqualTo(4);
        assertThat(stats.months().getFirst().month()).isEqualTo("2026-01");
        assertThat(stats.currentStreak()).isNull();
        assertThat(stats.longestStreak()).isNull();
        assertThat(stats.days()).isNull();
        assertThat(stats.hours()).isNull();
    }
}
