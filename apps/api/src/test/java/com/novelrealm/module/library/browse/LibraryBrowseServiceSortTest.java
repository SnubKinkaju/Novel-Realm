package com.novelrealm.module.library.browse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.novelrealm.PostgresContainerConfiguration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class LibraryBrowseServiceSortTest {
    private final JdbcClient jdbc;
    private final MockMvc mvc;
    private final ObjectMapper mapper;

    @Autowired
    LibraryBrowseServiceSortTest(JdbcClient jdbc, MockMvc mvc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mvc = mvc;
        this.mapper = mapper;
    }

    private String email;
    private long reader;
    private long alpha;
    private long beta;
    private long gamma;

    @BeforeEach
    void seed() {
        email = UUID.randomUUID() + "@example.test";
        reader = jdbc.sql("INSERT INTO users(pseudo,email,created_at,updated_at) VALUES (?,?,now(),now()) RETURNING id")
                .param(email.substring(0, 12)).param(email).query(Long.class).single();
        gamma = followed("Gamma");
        alpha = followed("Alpha");
        beta = followed("Beta");
    }

    @AfterEach
    void deleteFixtures() {
        jdbc.sql("DELETE FROM users WHERE id=?").param(reader).update();
        jdbc.sql("DELETE FROM novels WHERE id IN (?,?,?)").param(alpha).param(beta).param(gamma).update();
    }

    private long followed(String title) {
        long novel = jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels(title,author,description,status,created_at,updated_at)
                    VALUES (?,'Author','Text','ONGOING','2025-01-01','2025-01-01') RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """).param(title).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO library_entry(user_id,novel_id,edition_id,status,added_at)
                SELECT ?,novel_id,id,'READING','2025-01-01' FROM novel_editions WHERE novel_id=?
                """).param(reader).param(novel).update();

        return novel;
    }

    private long chapter(long novel, int number, String fetchedAt) {
        return jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number,title,content,created_at,updated_at)
                SELECT novel_id, id, ?,'Chapter','Text',CAST(? AS timestamp),CAST(? AS timestamp)
                FROM novel_editions WHERE novel_id = ? RETURNING id
                """).param(number).param(fetchedAt).param(fetchedAt).param(novel).query(Long.class).single();
    }

    private void read(long chapter, String readAt) {
        jdbc.sql("INSERT INTO chapter_progress(user_id,chapter_id,is_read,read_at) VALUES (?,?,true,CAST(? AS timestamp))")
                .param(reader).param(chapter).param(readAt).update();
    }

    private List<String> titles(String sort, String direction, int seed) throws Exception {
        String path = "/api/library/items?sort=" + sort + "&direction=" + direction + "&seed=" + seed;
        var response = mvc.perform(MockMvcRequestBuilders.get(path).with(user(email))).andReturn().getResponse();

        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        List<String> titles = new ArrayList<>();

        for (JsonNode item : mapper.readTree(response.getContentAsString()).at("/items/content")) {
            titles.add(item.at("/novel/title").asString());
        }

        return titles;
    }

    private List<String> found(String query) throws Exception {
        var response = mvc.perform(MockMvcRequestBuilders.get("/api/library/items").param("q", query).with(user(email)))
                .andReturn().getResponse();

        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        List<String> titles = new ArrayList<>();

        for (JsonNode item : mapper.readTree(response.getContentAsString()).at("/items/content")) {
            titles.add(item.at("/novel/title").asString());
        }

        return titles;
    }

    private List<String> titles(String sort, String direction) throws Exception {
        return titles(sort, direction, 0);
    }

    @Test
    void theChapterCountRanksNovelsAndTiesKeepTheTitleOrderInBothDirections() throws Exception {
        chapter(gamma, 1, "2025-01-01");
        chapter(gamma, 2, "2025-01-01");
        chapter(alpha, 1, "2025-01-01");
        chapter(beta, 1, "2025-01-01");

        assertThat(titles("TOTAL_CHAPTERS", "ASCENDING")).containsExactly("Alpha", "Beta", "Gamma");
        assertThat(titles("TOTAL_CHAPTERS", "DESCENDING")).containsExactly("Gamma", "Alpha", "Beta");
    }

    @Test
    void aNovelNeverReadRanksLowestByLastRead() throws Exception {
        read(chapter(gamma, 1, "2025-01-01"), "2025-03-01");
        read(chapter(beta, 1, "2025-01-01"), "2025-02-01");

        assertThat(titles("LAST_READ", "ASCENDING")).containsExactly("Alpha", "Beta", "Gamma");
        assertThat(titles("LAST_READ", "DESCENDING")).containsExactly("Gamma", "Beta", "Alpha");
    }

    @Test
    void novelsWithUnreadChaptersStayAheadOfFinishedOnesInBothDirections() throws Exception {
        read(chapter(alpha, 1, "2025-01-01"), "2025-02-01");
        chapter(beta, 1, "2025-01-01");
        chapter(gamma, 1, "2025-01-01");
        chapter(gamma, 2, "2025-01-01");

        assertThat(titles("UNREAD", "ASCENDING")).containsExactly("Beta", "Gamma", "Alpha");
        assertThat(titles("UNREAD", "DESCENDING")).containsExactly("Gamma", "Beta", "Alpha");
    }

    @Test
    void theLastUpdateCheckFallsBackToTheNovelsOwnUpdateWithoutASourceSync() throws Exception {
        jdbc.sql("UPDATE novels SET last_synced_at='2025-03-01T00:00:00Z' WHERE id=?").param(beta).update();
        jdbc.sql("UPDATE novels SET updated_at='2025-02-01' WHERE id=?").param(gamma).update();

        assertThat(titles("LAST_UPDATE", "ASCENDING")).containsExactly("Alpha", "Gamma", "Beta");
        assertThat(titles("LAST_UPDATE", "DESCENDING")).containsExactly("Beta", "Gamma", "Alpha");
    }

    @Test
    void theLatestChapterPrefersTheSourceDateAndTheFetchDateUsesTheNewestChapter() throws Exception {
        chapter(alpha, 1, "2025-04-01");
        chapter(beta, 1, "2025-02-01");
        chapter(gamma, 1, "2025-03-01");
        jdbc.sql("UPDATE novels SET source_last_chapter_at='2025-05-01T00:00:00Z' WHERE id=?").param(beta).update();

        assertThat(titles("LATEST_CHAPTER", "DESCENDING")).containsExactly("Beta", "Alpha", "Gamma");
        assertThat(titles("CHAPTER_FETCH_DATE", "DESCENDING")).containsExactly("Alpha", "Gamma", "Beta");
    }

    @Test
    void theAdditionDateRanksAndEqualDatesFallBackToTheTitle() throws Exception {
        jdbc.sql("UPDATE library_entry SET added_at='2025-02-01' WHERE user_id=? AND novel_id=?")
                .param(reader).param(gamma).update();

        assertThat(titles("ADDED", "ASCENDING")).containsExactly("Alpha", "Beta", "Gamma");
        assertThat(titles("ADDED", "DESCENDING")).containsExactly("Gamma", "Alpha", "Beta");
        assertThat(titles("TITLE", "DESCENDING")).containsExactly("Gamma", "Beta", "Alpha");
    }

    @Test
    void theSearchIgnoresAccentsAndCaseOnBothSides() throws Exception {
        jdbc.sql("UPDATE novels SET title='Les Marées d''Ardent' WHERE id=?").param(gamma).update();
        jdbc.sql("UPDATE novels SET author='Hélène' WHERE id=?").param(alpha).update();

        assertThat(found("marees")).containsExactly("Les Marées d'Ardent");
        assertThat(found("MARÉES")).containsExactly("Les Marées d'Ardent");
        assertThat(found("helene")).containsExactly("Alpha");
    }

    @Test
    void aRandomOrderHoldsForItsSeedAndAnotherSeedReshufflesIt() throws Exception {
        Set<List<String>> orders = new HashSet<>();

        for (int seed = 1; seed <= 12; seed++) {
            orders.add(titles("RANDOM", "ASCENDING", seed));
        }

        assertThat(titles("RANDOM", "ASCENDING", 7)).isEqualTo(titles("RANDOM", "ASCENDING", 7));
        assertThat(titles("RANDOM", "ASCENDING", 7)).containsExactlyInAnyOrder("Alpha", "Beta", "Gamma");
        assertThat(orders).hasSizeGreaterThan(1);
    }
}
