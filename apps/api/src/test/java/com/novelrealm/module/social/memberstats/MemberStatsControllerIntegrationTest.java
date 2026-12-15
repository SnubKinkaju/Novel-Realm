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
                    INSERT INTO novels(title, author, description, status, created_at, updated_at)
                    VALUES ('Book', 'Writer', '', 'ONGOING', now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """).query(Long.class).single();
        long chapter = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT novel_id, id, 1, 'Title', 'Text', now(), now()
                FROM novel_editions WHERE novel_id = ? RETURNING id
                """).param(novel).query(Long.class).single();
        jdbc.sql("INSERT INTO chapter_progress(user_id, chapter_id, is_read, read_at) VALUES (?, ?, true, now())")
                .params(author, chapter).update();
    }

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM novels WHERE id = ?").param(novel).update();
        jdbc.sql("DELETE FROM users WHERE id IN (:ids)").param("ids", users).update();
    }

    @Test
    void theMemberSeesEveryFigureAndOthersOnlyWhatTheMemberShows() throws Exception {
        JsonNode own = call(author, "?period=ALL&tz=Europe/Paris", 200);

        assertThat(own.get("chaptersRead").asLong()).isEqualTo(1);
        assertThat(own.get("novelsCompleted").asLong()).isEqualTo(1);
        assertThat(own.get("currentStreak").asLong()).isEqualTo(1);
        assertThat(own.at("/topNovels/0/title").asString()).isEqualTo("Book");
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
    void aWorkMergedFromAnotherSourceIsFinishedOnceTheEditionTheMemberFollowsIsRead() throws Exception {
        long merged = jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language, merged_at)
                VALUES (?, 'romans', '/roman/' || ?, 'fr', now()) RETURNING id
                """).params(novel, novel).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT ?, ?, number, 'Title', '', now(), now() FROM generate_series(1, 3) AS number
                """).params(novel, merged).update();

        assertThat(call(author, "?period=ALL&tz=Europe/Paris", 200).get("novelsCompleted").asLong()).isOne();

        jdbc.sql("""
                INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                VALUES (?, ?, ?, 'READING', now())
                """).params(author, novel, merged).update();

        assertThat(call(author, "?period=ALL&tz=Europe/Paris", 200).get("novelsCompleted").asLong()).isZero();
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
