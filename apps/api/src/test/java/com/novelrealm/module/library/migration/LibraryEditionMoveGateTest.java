package com.novelrealm.module.library.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.PostgresContainerConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class LibraryEditionMoveGateTest {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final LocalDateTime ADDED = LocalDateTime.parse("2026-01-02T03:04:05");

    @Autowired private JdbcClient jdbc;
    @Autowired private MockMvc mvc;

    private final List<Long> works = new ArrayList<>();
    private String email;
    private long member;
    private Work old;
    private Work other;

    @BeforeEach
    void prepare() {
        email = UUID.randomUUID().toString().substring(0, 12) + "@move.test";
        member = jdbc.sql("INSERT INTO users (pseudo, email, created_at, updated_at) VALUES (?, ?, now(), now()) "
                + "RETURNING id").params("move" + email.substring(0, 8), email).query(Long.class).single();
        old = work("Old site", 4);
        other = work("New site", 5);
    }

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM novels WHERE id IN (:ids)").param("ids", works).update();
        jdbc.sql("DELETE FROM users WHERE id = ?").param(member).update();
    }

    @Test
    void aMoveToAnotherWorkCarriesTheEntryTheShelvesTheReadingAndTheViewAndLeavesTheOldWorkItsReviews()
            throws Exception {
        follow(old, "READING");
        long shelf = shelf("Favourites");
        shelve(shelf, old.novelId());
        read(old.chapter(0), true, 100);
        read(old.chapter(1), false, 40);
        bookmark(old.chapter(1));
        jdbc.sql("INSERT INTO chapter_list_view (user_id, novel_id, sort_by) VALUES (?, ?, 'TITLE')")
                .params(member, old.novelId()).update();
        jdbc.sql("INSERT INTO review (user_id, novel_id, rating, created_at, updated_at) VALUES (?, ?, 4, now(), now())")
                .params(member, old.novelId()).update();

        JsonNode moved = move(old.novelId(), other.editionId(), pairs(old, other, 0, 1), Options.ALL, 200);

        assertThat(moved.get("novelId").asLong()).isEqualTo(other.novelId());
        assertThat(moved.get("status").asString()).isEqualTo("READING");
        assertThat(moved.get("addedAt").asString()).isEqualTo("2026-01-02T03:04:05Z");
        assertThat(entries()).containsExactly(Map.of("novel_id", other.novelId(), "edition_id", other.editionId()));
        assertThat(shelvesOf(other.novelId())).containsExactly(shelf);
        assertThat(shelvesOf(old.novelId())).isEmpty();
        assertThat(progress()).containsExactlyInAnyOrder(
                Map.of("chapter_id", other.chapter(0), "is_read", true, "scroll_position", 100),
                Map.of("chapter_id", other.chapter(1), "is_read", false, "scroll_position", 40));
        assertThat(bookmarks()).containsExactly(other.chapter(1));
        assertThat(jdbc.sql("SELECT sort_by FROM chapter_list_view WHERE user_id = ? AND novel_id = ?")
                .params(member, other.novelId()).query(String.class).single()).isEqualTo("TITLE");
        assertThat(count("SELECT count(*) FROM review WHERE user_id = ? AND novel_id = ?", old.novelId())).isOne();
    }

    @Test
    void aCopyKeepsTheOldEntryAndWhatWasReadThereAndJoinsTheLibraryNow() throws Exception {
        follow(old, "COMPLETED");
        read(old.chapter(2), true, 100);

        JsonNode copied = move(old.novelId(), other.editionId(), pairs(old, other, 2), Options.COPY, 200);

        assertThat(copied.get("status").asString()).isEqualTo("COMPLETED");
        assertThat(copied.get("addedAt").asString()).isNotEqualTo("2026-01-02T03:04:05Z");
        assertThat(entries()).containsExactlyInAnyOrder(
                Map.of("novel_id", old.novelId(), "edition_id", old.editionId()),
                Map.of("novel_id", other.novelId(), "edition_id", other.editionId()));
        assertThat(progress()).extracting(row -> row.get("chapter_id"))
                .containsExactlyInAnyOrder(old.chapter(2), other.chapter(2));
    }

    @Test
    void withinOneWorkTheEntryOnlyChangesEditionAndTheReadingFollowsIt() throws Exception {
        Work second = secondEdition(old, 3);
        follow(old, "PAUSED");
        long shelf = shelf("Paused");
        shelve(shelf, old.novelId());
        read(old.chapter(0), true, 100);

        JsonNode moved = move(old.novelId(), second.editionId(), pairs(old, second, 0), Options.COPY, 200);

        assertThat(moved.get("novelId").asLong()).isEqualTo(old.novelId());
        assertThat(moved.get("addedAt").asString()).isEqualTo("2026-01-02T03:04:05Z");
        assertThat(entries()).containsExactly(Map.of("novel_id", old.novelId(), "edition_id", second.editionId()));
        assertThat(shelvesOf(old.novelId())).containsExactly(shelf);
        assertThat(progress()).extracting(row -> row.get("chapter_id")).containsExactly(second.chapter(0));
    }

    @Test
    void theOptionsLeftOffCarryNeitherTheChaptersNorTheShelves() throws Exception {
        follow(old, "READING");
        shelve(shelf("Kept apart"), old.novelId());
        read(old.chapter(0), true, 100);
        bookmark(old.chapter(0));

        move(old.novelId(), other.editionId(), pairs(old, other, 0), Options.NOTHING, 200);

        assertThat(entries()).containsExactly(Map.of("novel_id", other.novelId(), "edition_id", other.editionId()));
        assertThat(shelvesOf(other.novelId())).isEmpty();
        assertThat(progress()).extracting(row -> row.get("chapter_id")).containsExactly(old.chapter(0));
        assertThat(bookmarks()).containsExactly(old.chapter(0));
    }

    @Test
    void aMemberFollowingTheOtherWorkAlreadyKeepsOneEntryInTheNewEditionAndWhatTheyReadThere() throws Exception {
        Work second = secondEdition(other, 5);
        follow(old, "READING");
        follow(other, "PLAN_TO_READ");
        read(old.chapter(0), false, 30);
        read(second.chapter(0), true, 100);

        move(old.novelId(), second.editionId(), pairs(old, second, 0), Options.ALL, 200);

        assertThat(entries()).containsExactly(Map.of("novel_id", other.novelId(), "edition_id", second.editionId()));
        assertThat(jdbc.sql("SELECT status FROM library_entry WHERE user_id = ?").param(member).query(String.class)
                .single()).isEqualTo("READING");
        assertThat(progress()).containsExactly(
                Map.of("chapter_id", second.chapter(0), "is_read", true, "scroll_position", 100));
    }

    @Test
    void refusesAChapterOutsideEitherEditionOrNamedTwiceAndAMapPastFiveThousandChapters() throws Exception {
        follow(old, "READING");
        String outsideOld = pairsOf(List.of(other.chapter(0)), List.of(other.chapter(1)));
        String outsideNew = pairsOf(List.of(old.chapter(0)), List.of(old.chapter(1)));
        String twice = pairsOf(List.of(old.chapter(0), old.chapter(1)), List.of(other.chapter(0), other.chapter(0)));
        String tooMany = pairsOf(Collections.nCopies(LibraryEditionMoveRequest.MAX_CHAPTERS + 1, old.chapter(0)),
                Collections.nCopies(LibraryEditionMoveRequest.MAX_CHAPTERS + 1, other.chapter(0)));

        assertThat(code(move(old.novelId(), other.editionId(), outsideOld, Options.ALL, 422)))
                .isEqualTo("CHAPTER_MAP_MISMATCH");
        assertThat(code(move(old.novelId(), other.editionId(), outsideNew, Options.ALL, 422)))
                .isEqualTo("CHAPTER_MAP_MISMATCH");
        assertThat(code(move(old.novelId(), other.editionId(), twice, Options.ALL, 422)))
                .isEqualTo("CHAPTER_MAP_MISMATCH");
        assertThat(code(move(old.novelId(), other.editionId(), tooMany, Options.ALL, 400)))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(entries()).containsExactly(Map.of("novel_id", old.novelId(), "edition_id", old.editionId()));
    }

    @Test
    void answersNotFoundOutsideTheLibraryOrForAnUnknownEditionAndNothingForTheEditionFollowedAlready()
            throws Exception {
        assertThat(code(move(old.novelId(), other.editionId(), "[]", Options.ALL, 404)))
                .isEqualTo("LIBRARY_ENTRY_NOT_FOUND");

        follow(old, "READING");

        assertThat(code(move(old.novelId(), Long.MAX_VALUE, "[]", Options.ALL, 404))).isEqualTo("EDITION_NOT_FOUND");
        assertThat(move(old.novelId(), old.editionId(), "[]", Options.ALL, 200).get("editionId").asLong())
                .isEqualTo(old.editionId());
        assertThat(entries()).containsExactly(Map.of("novel_id", old.novelId(), "edition_id", old.editionId()));
    }

    @Test
    void listsTheEditionOfEachNovelOfTheLibraryAndWhatTheMemberReadInOne() throws Exception {
        follow(old, "READING");
        read(old.chapter(1), true, 100);
        bookmark(old.chapter(3));

        JsonNode editions = read(get("/api/library/editions"));
        JsonNode reading = read(get("/api/library/" + old.novelId() + "/edition"));

        assertThat(editions).hasSize(1);
        assertThat(editions.get(0).get("novel").get("title").asString()).isEqualTo("Old site");
        assertThat(editions.get(0).get("edition").get("id").asLong()).isEqualTo(old.editionId());
        assertThat(editions.get(0).get("edition").get("source").asString()).isEqualTo("legacy");
        assertThat(reading.get("chapterCount").asLong()).isEqualTo(4);
        assertThat(reading.get("latestNumber").decimalValue()).isEqualByComparingTo("4");
        assertThat(reading.get("chapters")).extracting(chapter -> chapter.get("id").asLong(),
                chapter -> chapter.get("read").asBoolean(), chapter -> chapter.get("bookmarked").asBoolean())
                .containsExactly(tuple(old.chapter(1), true, false),
                        tuple(old.chapter(3), false, true));
    }

    private JsonNode move(long novelId, long editionId, String map, Options options, int expected) throws Exception {
        String body = """
                {"toEditionId": %d, "chapterMap": %s, "readChapters": %b, "categories": %b, "keepOldEntry": %b}
                """.formatted(editionId, map, options.chapters(), options.shelves(), options.keep());
        MockHttpServletRequestBuilder request = put("/api/library/" + novelId + "/edition").with(csrf())
                .with(user(email)).contentType(MediaType.APPLICATION_JSON).content(body);
        String answer = mvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        return JSON.readTree(answer);
    }

    private JsonNode read(MockHttpServletRequestBuilder request) throws Exception {
        String body = mvc.perform(request.with(user(email))).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        return JSON.readTree(body);
    }

    private static String pairs(Work from, Work to, int... indexes) {
        List<Long> fromIds = new ArrayList<>();
        List<Long> toIds = new ArrayList<>();

        for (int index : indexes) {
            fromIds.add(from.chapter(index));
            toIds.add(to.chapter(index));
        }

        return pairsOf(fromIds, toIds);
    }

    private static String pairsOf(List<Long> from, List<Long> to) {
        List<String> pairs = new ArrayList<>();

        for (int index = 0; index < from.size(); index++) {
            pairs.add("{\"fromChapterId\": %d, \"toChapterId\": %d}".formatted(from.get(index), to.get(index)));
        }

        return "[" + String.join(",", pairs) + "]";
    }

    private static String code(JsonNode error) {
        return error.get("code").asString();
    }

    private long count(String query, long id) {
        return jdbc.sql(query).params(member, id).query(Long.class).single();
    }

    private List<Map<String, @Nullable Object>> entries() {
        return jdbc.sql("SELECT novel_id, edition_id FROM library_entry WHERE user_id = ?").param(member).query()
                .listOfRows();
    }

    private List<Map<String, @Nullable Object>> progress() {
        return jdbc.sql("SELECT chapter_id, is_read, scroll_position FROM chapter_progress WHERE user_id = ?")
                .param(member).query().listOfRows();
    }

    private List<Long> bookmarks() {
        return jdbc.sql("SELECT chapter_id FROM chapter_favorite WHERE user_id = ?").param(member)
                .query((row, index) -> row.getLong(1)).list();
    }

    private List<Long> shelvesOf(long novelId) {
        return jdbc.sql("SELECT category_id FROM category_novel WHERE user_id = ? AND novel_id = ?")
                .params(member, novelId).query((row, index) -> row.getLong(1)).list();
    }

    /** A work with its own edition and chapters numbered from 1 by their source. */
    private Work work(String title, int chapters) {
        long novelId = jdbc.sql("""
                INSERT INTO novels (title, author, description, status, created_at, updated_at)
                VALUES (?, 'Author', '', 'ONGOING', now(), now()) RETURNING id
                """).param(title).query(Long.class).single();
        works.add(novelId);

        return edition(novelId, chapters);
    }

    private Work secondEdition(Work work, int chapters) {
        return edition(work.novelId(), chapters);
    }

    private Work edition(long novelId, int chapters) {
        long editionId = jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language)
                VALUES (?, 'legacy', ?, 'en') RETURNING id
                """).params(novelId, "/move/" + UUID.randomUUID()).query(Long.class).single();
        List<Long> chapterIds = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, source_number, title, content, created_at,
                                      updated_at)
                SELECT ?, ?, number, number, 'Chapter ' || number, '', now(), now()
                FROM generate_series(1, ?) AS number ORDER BY number RETURNING id
                """).params(novelId, editionId, chapters).query((row, index) -> row.getLong(1)).list();

        return new Work(novelId, editionId, chapterIds);
    }

    private void follow(Work work, String status) {
        jdbc.sql("INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at) VALUES (?, ?, ?, ?, ?)")
                .params(member, work.novelId(), work.editionId(), status, ADDED).update();
    }

    private long shelf(String name) {
        return jdbc.sql("INSERT INTO categories (user_id, name) VALUES (?, ?) RETURNING id").params(member, name)
                .query(Long.class).single();
    }

    private void shelve(long shelf, long novelId) {
        jdbc.sql("INSERT INTO category_novel (category_id, novel_id, user_id) VALUES (?, ?, ?)")
                .params(shelf, novelId, member).update();
    }

    private void read(long chapterId, boolean finished, int position) {
        jdbc.sql("""
                INSERT INTO chapter_progress (user_id, chapter_id, is_read, scroll_position, read_at, last_opened_at)
                VALUES (?, ?, ?, ?, now(), now())
                """).params(member, chapterId, finished, position).update();
    }

    private void bookmark(long chapterId) {
        jdbc.sql("INSERT INTO chapter_favorite (user_id, chapter_id, favorited_at) VALUES (?, ?, now())")
                .params(member, chapterId).update();
    }

    private record Work(long novelId, long editionId, List<Long> chapterIds) {

        long chapter(int index) {
            return chapterIds.get(index);
        }
    }

    /** Mihon's options: the chapters read, the shelves, and the copy that keeps the old entry. */
    private record Options(boolean chapters, boolean shelves, boolean keep) {
        static final Options ALL = new Options(true, true, false);
        static final Options COPY = new Options(true, true, true);
        static final Options NOTHING = new Options(false, false, false);
    }
}
