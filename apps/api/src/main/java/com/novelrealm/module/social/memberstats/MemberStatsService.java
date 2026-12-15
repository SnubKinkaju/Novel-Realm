package com.novelrealm.module.social.memberstats;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.module.social.memberstats.MemberStatsResponse.StatsDayResponse;
import com.novelrealm.module.social.memberstats.MemberStatsResponse.StatsGenreResponse;
import com.novelrealm.module.social.memberstats.MemberStatsResponse.StatsMonthResponse;
import com.novelrealm.module.social.memberstats.MemberStatsResponse.StatsNovelResponse;
import com.novelrealm.module.social.memberstats.MemberStatsResponse.StatsPeriod;

/**
 * The stats of a member over a period, from the chapters they finished and the novels these belong to, each reading
 * dated in the zone of the viewer. A chapter is dated by its last finished reading, else by its last activity, which
 * the table keeps without a zone, in UTC.
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
class MemberStatsService {

    private static final String READ_NOVELS = """
            SELECT DISTINCT ch.novel_id FROM chapter_progress cp JOIN chapters ch ON ch.id = cp.chapter_id
            WHERE cp.user_id = :member AND cp.is_read
            """;

    private static final int TOP_GENRES = 6;
    private static final int TOP_NOVELS = 3;
    private static final int CALENDAR_DAYS = 182;
    private static final int MONTHS = 12;
    private static final int HOURS = 24;

    private final JdbcClient jdbc;
    private final SocialAccessService access;

    MemberStatsService(JdbcClient jdbc, SocialAccessService access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    MemberStatsResponse stats(String email, MemberStatsRequest request) {
        long viewer = viewer(email, request);
        var zone = request.zone();
        var scope = new Scope(request.period(), zone, LocalDate.now(zone), viewer == request.member());

        return compute(readings(request.member()), library(request.member()), scope);
    }

    /** Who reads: the caller, or nobody in particular for the preview of one's own profile as members see it. */
    private long viewer(String email, MemberStatsRequest request) {
        long caller = access.viewer(email);
        long member = request.member();

        if (request.preview() && caller != member) {
            throw SocialAccessService.unavailable();
        }

        long viewer = request.preview() ? 0 : caller;
        boolean shown = viewer == member || jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM users u JOIN social_preference p ON p.user_id = u.id
                    WHERE u.id = :member AND p.show_stats AND social_can_read(:viewer, u.id))
                """).param("member", member).param("viewer", viewer).query(Boolean.class).single();

        if (!shown) {
            throw SocialAccessService.unavailable();
        }

        return viewer;
    }

    private List<Reading> readings(long member) {
        return jdbc.sql("""
                SELECT ch.novel_id, coalesce(cp.last_finished_at, cp.read_at AT TIME ZONE 'UTC') AS read_time
                FROM chapter_progress cp JOIN chapters ch ON ch.id = cp.chapter_id
                WHERE cp.user_id = :member AND cp.is_read
                """).param("member", member)
                .query((row, index) -> new Reading(row.getLong("novel_id"),
                        row.getObject("read_time", OffsetDateTime.class).toInstant()))
                .list();
    }

    private Library library(long member) {
        // A work merged from two sources holds the chapters of both: it is finished once the edition the member follows
        // it through, else its default one, is read to its end.
        Map<Long, Novel> novels = jdbc.sql("""
                SELECT n.id, n.title, n.cover_image_url,
                       count(c.id) > 0 AND count(c.id) = count(p.chapter_id) AS finished
                FROM novels n
                CROSS JOIN LATERAL (SELECT coalesce(
                    (SELECT le.edition_id FROM library_entry le WHERE le.user_id = :member AND le.novel_id = n.id),
                    (SELECT e.id FROM novel_editions e WHERE e.novel_id = n.id
                     ORDER BY e.merged_at ASC NULLS FIRST, e.id LIMIT 1)) AS id) edition
                LEFT JOIN chapters c ON c.edition_id = edition.id
                LEFT JOIN chapter_progress p ON p.chapter_id = c.id AND p.user_id = :member AND p.is_read
                WHERE n.id IN (%s)
                GROUP BY n.id, n.title, n.cover_image_url
                """.formatted(READ_NOVELS)).param("member", member)
                .query((row, index) -> Map.entry(row.getLong("id"),
                        new Novel(row.getString("title"), row.getString("cover_image_url"),
                                row.getBoolean("finished"))))
                .list().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        Map<Long, List<Genre>> genres = jdbc.sql("""
                SELECT ng.novel_id, g.id, g.name FROM novel_genre ng JOIN genres g ON g.id = ng.genre_id
                WHERE ng.novel_id IN (%s)
                """.formatted(READ_NOVELS)).param("member", member)
                .query((row, index) -> Map.entry(row.getLong("novel_id"), new Genre(row.getLong("id"), row.getString("name"))))
                .list().stream().collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));

        return new Library(novels, genres);
    }

    /** The stats of the period of {@code scope}, from every reading of the member. */
    static MemberStatsResponse compute(List<Reading> readings, Library library, Scope scope) {
        List<Read> all = readings.stream().map(r -> new Read(r.novelId(), LocalDateTime.ofInstant(r.time(), scope.zone())))
                .toList();
        List<Read> period = all.stream().filter(read -> scope.covers(read.time())).toList();
        Set<LocalDate> days = period.stream().map(read -> read.time().toLocalDate()).collect(Collectors.toCollection(TreeSet::new));
        boolean owner = scope.owner();

        return new MemberStatsResponse(scope.period(), scope.period() == StatsPeriod.YEAR ? scope.today().getYear() : null,
                period.size(), completed(all, library, scope), days.size(),
                owner ? currentStreak(all, scope.today()) : null, owner ? longestStreak(days) : null,
                months(all, scope), owner ? calendar(all, scope.today()) : null, owner ? hours(period) : null,
                genres(period, library), topNovels(period, library));
    }

    /** The novels whose every chapter is read, the last of them within the period. */
    private static long completed(List<Read> all, Library library, Scope scope) {
        Map<Long, List<Read>> byNovel = all.stream().collect(Collectors.groupingBy(Read::novelId));

        return byNovel.entrySet().stream().filter(entry -> {
            Novel novel = library.novels().get(entry.getKey());
            LocalDateTime last = entry.getValue().stream().map(Read::time).max(Comparator.naturalOrder()).orElseThrow();

            return novel != null && novel.finished() && scope.covers(last);
        }).count();
    }

    /** The consecutive reading days up to today; a run that reached yesterday still runs. */
    private static long currentStreak(List<Read> all, LocalDate today) {
        Set<LocalDate> days = all.stream().map(read -> read.time().toLocalDate()).collect(Collectors.toSet());
        LocalDate day = days.contains(today) ? today : today.minusDays(1);
        long streak = 0;

        while (days.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }

        return streak;
    }

    private static long longestStreak(Set<LocalDate> sortedDays) {
        long longest = 0;
        long current = 0;
        LocalDate previous = null;

        for (LocalDate day : sortedDays) {
            current = previous != null && previous.plusDays(1).equals(day) ? current + 1 : 1;
            longest = Math.max(longest, current);
            previous = day;
        }

        return longest;
    }

    /** The twelve months of the year, or the last twelve for the whole history. */
    private static List<StatsMonthResponse> months(List<Read> all, Scope scope) {
        Map<YearMonth, Long> counts = all.stream().collect(Collectors.groupingBy(read -> YearMonth.from(read.time()),
                Collectors.counting()));
        YearMonth first = scope.period() == StatsPeriod.YEAR ? YearMonth.of(scope.today().getYear(), 1)
                : YearMonth.from(scope.today()).minusMonths(MONTHS - 1L);

        return IntStream.range(0, MONTHS).mapToObj(first::plusMonths)
                .map(month -> new StatsMonthResponse(month.toString(), counts.getOrDefault(month, 0L))).toList();
    }

    private static List<StatsDayResponse> calendar(List<Read> all, LocalDate today) {
        Map<LocalDate, Long> counts = all.stream().collect(Collectors.groupingBy(read -> read.time().toLocalDate(),
                Collectors.counting()));
        LocalDate first = today.minusDays(CALENDAR_DAYS - 1L);

        return LongStream.range(0, CALENDAR_DAYS).mapToObj(first::plusDays)
                .map(day -> new StatsDayResponse(day, counts.getOrDefault(day, 0L))).toList();
    }

    private static List<Long> hours(List<Read> period) {
        long[] counts = new long[HOURS];
        period.forEach(read -> counts[read.time().getHour()]++);

        return LongStream.of(counts).boxed().toList();
    }

    private static List<StatsGenreResponse> genres(List<Read> period, Library library) {
        Map<Genre, Long> counts = period.stream()
                .flatMap(read -> library.genres().getOrDefault(read.novelId(), List.of()).stream())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        return counts.entrySet().stream()
                .sorted(Map.Entry.<Genre, Long>comparingByValue().reversed()
                        .thenComparing(entry -> entry.getKey().name()))
                .limit(TOP_GENRES)
                .map(entry -> new StatsGenreResponse(entry.getKey().id(), entry.getKey().name(), entry.getValue())).toList();
    }

    private static List<StatsNovelResponse> topNovels(List<Read> period, Library library) {
        Map<Long, Long> counts = period.stream().collect(Collectors.groupingBy(Read::novelId, Collectors.counting()));

        return counts.entrySet().stream()
                .filter(entry -> library.novels().containsKey(entry.getKey()))
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed().thenComparing(Map.Entry::getKey))
                .limit(TOP_NOVELS)
                .map(entry -> {
                    Novel novel = Objects.requireNonNull(library.novels().get(entry.getKey()));

                    return new StatsNovelResponse(entry.getKey(), novel.title(), novel.coverUrl(), entry.getValue());
                }).toList();
    }

    record Reading(long novelId, Instant time) {}

    record Genre(long id, String name) {}

    /** A novel read, {@code finished} once every chapter of the edition the member reads it in is read. */
    record Novel(String title, @Nullable String coverUrl, boolean finished) {}

    /** What the readings refer to: the novels read, whether each is finished, and their genres. */
    record Library(Map<Long, Novel> novels, Map<Long, List<Genre>> genres) {}

    record Scope(StatsPeriod period, ZoneId zone, LocalDate today, boolean owner) {

        boolean covers(LocalDateTime time) {
            return period == StatsPeriod.ALL || time.getYear() == today.getYear();
        }
    }

    private record Read(long novelId, LocalDateTime time) {}
}
