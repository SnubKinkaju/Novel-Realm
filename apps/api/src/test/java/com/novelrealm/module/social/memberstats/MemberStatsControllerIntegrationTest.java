package com.novelrealm.module.social.memberstats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.CatalogueRetentionGateTest.Works;
import com.novelrealm.module.sync.link.MemberReadingGateTest.MemberRows;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class MemberStatsControllerIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.shared();

    @Autowired private JdbcClient jdbc;
    @Autowired private MockMvc mvc;

    private final List<Long> users = new ArrayList<>();
    private long author;
    private long viewer;
    private long novel;

    @BeforeEach
    void prepare() {
        // The column comes with the customisation of the profile; the test schema may predate it.
        jdbc.sql("ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS show_stats boolean NOT NULL DEFAULT false").update();
        author = member();
        viewer = member();
        novel = jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels(title, author, created_at, updated_at)
                    VALUES ('Book', 'Writer', now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """).query(Long.class).single();
        long chapter = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, created_at, address)
                SELECT novel_id, id, 1, 'Title', now(), '/c/1'
                FROM novel_editions WHERE novel_id = ? RETURNING id
                """).param(novel).query(Long.class).single();
        new MemberRows(jdbc).read(author, chapter);
    }

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM users WHERE id IN (:ids)").param("ids", users).update();
        Works.remove(jdbc, List.of(novel));
    }

    @Test
    void theMemberSeesEveryFigureAndOthersOnlyWhatTheMemberShows() throws Exception {
        JsonNode own = call(author, "?period=ALL&tz=Europe/Paris", 200);

        assertThat(own.get("chaptersRead").asLong()).isEqualTo(1);
        assertThat(own.get("novelsCompleted").asLong()).isEqualTo(1);
        assertThat(own.get("currentStreak").asLong()).isEqualTo(1);
        assertThat(own.at("/topNovels/0/title").asString()).isEqualTo("Book");
        assertThat(own.at("/topNovels/0/novelRef/novelId").asLong()).isEqualTo(novel);
        call(viewer, "", 404);
        call(author, "?preview=true", 404);
        jdbc.sql("INSERT INTO social_preference(user_id, show_stats) VALUES (?, true)").param(author).update();

        JsonNode shown = call(viewer, "", 200);
        assertThat(shown.get("chaptersRead").asLong()).isEqualTo(1);
        assertThat(shown.get("currentStreak").isNull()).isTrue();
        assertThat(shown.get("days").isNull()).isTrue();
        assertThat(call(author, "?preview=true", 200).get("hours").isNull()).isTrue();
        call(author, "?tz=Mars/Olympus", 400);
    }

    @Test
    void aWorkReadInTwoEditionsIsOneWorkFinishedOnceOneOfThemIsReadToItsLastChapter() throws Exception {
        long merged = jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language, merged_at)
                VALUES (?, 'romans', '/roman/' || ?, 'fr', now()) RETURNING id
                """).params(novel, novel).query(Long.class).single();
        List<Long> chapters = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, created_at, address)
                SELECT ?, ?, number, 'Title', now(), '/c/' || number FROM generate_series(1, 3) AS number RETURNING id
                """).params(novel, merged).query((row, index) -> row.getLong(1)).list();
        jdbc.sql("DELETE FROM member_chapter WHERE user_id = ?").param(author).update();
        new MemberRows(jdbc).read(author, chapters.getFirst());

        JsonNode started = call(author, "?period=ALL&tz=Europe/Paris", 200);
        assertThat(started.get("chaptersRead").asLong()).isOne();
        assertThat(started.get("novelsCompleted").asLong()).isZero();

        chapters.forEach(chapter -> new MemberRows(jdbc).read(author, chapter));
        JsonNode finished = call(author, "?period=ALL&tz=Europe/Paris", 200);

        assertThat(finished.get("chaptersRead").asLong()).isEqualTo(3);
        assertThat(finished.get("novelsCompleted").asLong()).isOne();
        assertThat(finished.get("topNovels").size()).isOne();
    }

    @Test
    void aNovelTheCatalogueDoesNotHoldCountsItsChaptersAndNothingElse() throws Exception {
        long row = jdbc.sql("""
                INSERT INTO member_novel (user_id, source, address, title, favorite_at, seq)
                VALUES (?, 'romans', '/roman/unknown', 'Unknown', now(), 100) RETURNING id
                """).param(author).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO member_chapter (member_novel_id, user_id, address, name, number, read, finished_at, seq)
                VALUES (?, ?, '/roman/unknown/1', 'One', 1, true, now(), 101)
                """).params(row, author).update();

        JsonNode own = call(author, "?period=ALL&tz=Europe/Paris", 200);

        assertThat(own.get("chaptersRead").asLong()).isEqualTo(2);
        assertThat(own.get("novelsCompleted").asLong()).isOne();
        assertThat(own.get("topNovels").size()).isOne();
    }

    @Test
    void theReadingTimeIsWhatTheDevicesSpentOnTheChaptersReadOrStarted() throws Exception {
        long row = jdbc.sql("SELECT member_novel_id FROM member_chapter WHERE user_id = ?").param(author)
                .query(Long.class).single();
        jdbc.sql("UPDATE member_chapter SET read_duration_ms = 180000 WHERE user_id = ?").param(author).update();
        jdbc.sql("""
                INSERT INTO member_chapter (member_novel_id, user_id, address, name, number, read, last_read_at,
                                            last_read_changed_at, read_duration_ms, seq)
                VALUES (?, ?, '/c/2', 'Two', 2, false, now(), 1, 120000, 102)
                """).params(row, author).update();

        JsonNode own = call(author, "?period=ALL&tz=Europe/Paris", 200);

        assertThat(own.get("readingTimeMs").asLong()).isEqualTo(300_000);
        assertThat(own.get("chaptersRead").asLong()).isOne();
        assertThat(own.has("genres")).isFalse();
    }

    private JsonNode call(long member, String query, int expected) throws Exception {
        String response = mvc.perform(get("/api/members/" + author + "/stats" + query).with(user(email(member))))
                .andExpect(status().is(expected)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        return response.isEmpty() ? JSON.nullNode() : JSON.readTree(response);
    }

    private long member() {
        String pseudo = "Reader" + UUID.randomUUID().toString().substring(0, 8);
        long id = jdbc.sql("INSERT INTO users(pseudo, email, created_at, updated_at) VALUES (?, ?, now(), now()) RETURNING id")
                .params(pseudo, pseudo + "@example.test").query(Long.class).single();
        users.add(id);

        return id;
    }

    private String email(long member) {
        return jdbc.sql("SELECT email FROM users WHERE id = ?").param(member).query(String.class).single();
    }
}
