package com.novelrealm.module.reading.updates;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.PostgresContainerConfiguration;

@SpringBootTest
@Import(PostgresContainerConfiguration.class)
@Transactional
class UpdatesServiceTest {

    private static final String EMAIL = "updates@example.test";

    /** A chapter whose source gives no date. */
    private static final String UNDATED = "";

    private final JdbcClient jdbc;
    private final UpdatesService updates;

    private long reader;
    private long novel;

    @Autowired
    UpdatesServiceTest(JdbcClient jdbc, UpdatesService updates) {
        this.jdbc = jdbc;
        this.updates = updates;
    }

    @BeforeEach
    void makeLibrary() {
        reader = jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at) VALUES ('Reader', ?, now(), now()) RETURNING id
                """).param(EMAIL).query(Long.class).single();
        novel = jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels (title, author, description, status, created_at, updated_at)
                    VALUES ('Novel', 'Author', '', 'ONGOING', now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                SELECT ?, novel_id, id, 'READING', LOCALTIMESTAMP - INTERVAL '10 days'
                FROM novel_editions WHERE novel_id = ?
                """).params(reader, novel).update();
    }

    @Test
    void listsOnlyTheChaptersPublishedAfterTheNovelJoinedTheLibraryNewestFirst() {
        chapter(1, "20 days");
        long second = chapter(2, "5 days");
        long third = chapter(3, "1 day");

        List<UpdateEntryResponse> found = updates.recentUpdates(EMAIL);

        assertThat(found).extracting(UpdateEntryResponse::chapterId).containsExactly(third, second);
    }

    @Test
    void leavesTheChaptersOfAnotherEditionOfTheNovelOut() {
        long own = chapter(1, "1 day");
        jdbc.sql("""
                WITH merged AS (
                    INSERT INTO novel_editions (novel_id, source, address, language, merged_at)
                    VALUES (?, 'other', 'merged', 'en', now()) RETURNING id, novel_id)
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT novel_id, id, 1, 'Chapter', 'Text', LOCALTIMESTAMP - INTERVAL '1 day', now() FROM merged
                """).param(novel).update();

        List<UpdateEntryResponse> found = updates.recentUpdates(EMAIL);

        assertThat(found).extracting(UpdateEntryResponse::chapterId).containsExactly(own);
    }

    @Test
    void leavesOutAChapterThatTheReportOfAnotherMemberAloneVouchesFor() {
        long confirmed = chapter(1, "3 days");
        long mallory = jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at)
                VALUES ('Mallory', 'mallory@example.test', now(), now()) RETURNING id
                """).query(Long.class).single();
        long madeUp = chapter(2, "2 days");
        long own = chapter(3, "1 day");
        vouchedBy(madeUp, mallory);
        vouchedBy(own, reader);

        List<UpdateEntryResponse> found = updates.recentUpdates(EMAIL);

        assertThat(found).extracting(UpdateEntryResponse::chapterId).containsExactly(own, confirmed);
    }

    @Test
    void carriesTheReadStateTheBookmarkAndThePositionOfTheReader() {
        long chapter = chapter(1, "1 day");
        jdbc.sql("""
                INSERT INTO chapter_progress (user_id, chapter_id, is_read, scroll_position, read_at)
                VALUES (?, ?, false, 40, now())
                """).params(reader, chapter).update();
        jdbc.sql("INSERT INTO chapter_favorite (user_id, chapter_id, favorited_at) VALUES (?, ?, now())")
                .params(reader, chapter).update();

        UpdateEntryResponse found = updates.recentUpdates(EMAIL).getFirst();

        assertThat(found.read()).isFalse();
        assertThat(found.bookmarked()).isTrue();
        assertThat(found.scrollPosition()).isEqualTo(40);
    }

    @Test
    void datesAnUpdateByItsSourceNeverLaterThanItsReportAndListsTheUpdatesInThatOrder() {
        long dated = reportedChapter(1, "1 day", "3 days");
        long undated = reportedChapter(2, "2 days", UNDATED);
        long ahead = reportedChapter(3, "1 hour", "-1 day");
        long backfilled = reportedChapter(4, "1 hour", "20 days");

        List<UpdateEntryResponse> found = updates.recentUpdates(EMAIL);

        assertThat(found).extracting(UpdateEntryResponse::chapterId).containsExactly(ahead, undated, dated, backfilled);
        assertThat(found.get(0).publishedAt()).isEqualTo(reportedAt(ahead)).isBefore(Instant.now());
        assertThat(found.get(1).publishedAt()).isEqualTo(reportedAt(undated));
        assertThat(found.get(2).publishedAt()).isEqualTo(publishedAt(dated));
    }

    @Test
    void anOlderChapterReportedAfterTheNovelJoinedTheLibraryIsNoUpdateOncePastTheWindowOfItsDate() {
        reportedChapter(1, "1 day", "4 months");

        assertThat(updates.recentUpdates(EMAIL)).isEmpty();
    }

    /** A chapter reported this long ago and published at its source that long ago, or {@link #UNDATED}. */
    private long reportedChapter(int number, String reportedAgo, String publishedAgo) {
        return jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, address, published_at,
                                      created_at, updated_at)
                SELECT novel_id, id, ?, 'Chapter', '', '/chapter/' || ?, now() - CAST(NULLIF(?, '') AS interval),
                       timezone('UTC', now() - CAST(? AS interval)), now()
                FROM novel_editions WHERE novel_id = ? RETURNING id
                """).params(number, number, publishedAgo, reportedAgo, novel).query(Long.class).single();
    }

    private Instant reportedAt(long chapter) {
        return jdbc.sql("SELECT created_at AT TIME ZONE 'UTC' FROM chapters WHERE id = ?").param(chapter)
                .query(OffsetDateTime.class).single().toInstant();
    }

    private Instant publishedAt(long chapter) {
        return jdbc.sql("SELECT published_at FROM chapters WHERE id = ?").param(chapter)
                .query(OffsetDateTime.class).single().toInstant();
    }

    private void vouchedBy(long chapter, long member) {
        jdbc.sql("UPDATE chapters SET unconfirmed_by = ? WHERE id = ?").params(member, chapter).update();
    }

    private long chapter(int number, String age) {
        return jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT novel_id, id, ?, 'Chapter', 'Text', LOCALTIMESTAMP - CAST(? AS interval), now()
                FROM novel_editions WHERE novel_id = ? RETURNING id
                """).params(number, age, novel).query(Long.class).single();
    }
}
