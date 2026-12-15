package com.novelrealm.module.catalog.curation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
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

@SpringBootTest(properties = "app.admin-emails=" + WorkMergeGateTest.ADMIN)
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class WorkMergeGateTest {

    static final String ADMIN = "curator@merge.test";
    private static final String MERGE = "/api/admin/works/merge";
    private static final JsonMapper JSON = JsonMapper.shared();

    @Autowired private JdbcClient jdbc;
    @Autowired private MockMvc mvc;

    private final List<Long> users = new ArrayList<>();
    private final List<Long> works = new ArrayList<>();
    private String reader;

    @BeforeEach
    void prepare() {
        member(ADMIN);
        reader = UUID.randomUUID().toString().substring(0, 12) + "@merge.test";
        member(reader);
    }

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM work_merge WHERE kept_novel_id IN (:ids)").param("ids", works).update();
        jdbc.sql("DELETE FROM novels WHERE id IN (:ids)").param("ids", works).update();
        jdbc.sql("DELETE FROM users WHERE id IN (:ids)").param("ids", users).update();
    }

    @Test
    void theKeptWorkTakesTheEditionsAndChaptersOfTheAbsorbedWorkWhoseIdLeadsToIt() throws Exception {
        long kept = work("Kept", null);
        long absorbed = work("Absorbed", null);
        List<Long> keptChapters = chapters(kept, 2);
        List<Long> absorbedChapters = chapters(absorbed, 3);

        JsonNode merge = merge(ADMIN, kept, absorbed, 200);

        assertThat(merge.get("keptNovelId").asLong()).isEqualTo(kept);
        assertThat(merge.get("absorbedTitle").asString()).isEqualTo("Absorbed");
        assertThat(count("SELECT count(*) FROM novels WHERE id = ?", absorbed)).isZero();
        assertThat(count("SELECT count(*) FROM novel_editions WHERE novel_id = ?", kept)).isEqualTo(2);
        assertThat(jdbc.sql("SELECT id FROM chapters WHERE novel_id = ? ORDER BY id").param(kept)
                .query((row, number) -> row.getLong("id")).list())
                .containsExactlyElementsOf(concat(keptChapters, absorbedChapters));
        assertThat(read(get("/api/novels/" + absorbed)).get("id").asLong()).isEqualTo(kept);
        assertThat(read(get("/api/novels/" + absorbed)).get("editions").size()).isEqualTo(2);
        assertThat(read(get("/api/chapters/novel/" + absorbed))).extracting(chapter -> chapter.get("id").asLong())
                .containsExactlyElementsOf(keptChapters);
    }

    @Test
    void thePageOfTheNovelByAnAbsorbedIdReadsTheKeptWorkInTheEditionTheReaderFollows() throws Exception {
        long kept = work("Kept", null);
        long absorbed = work("Absorbed", null);
        chapters(kept, 2);
        List<Long> followed = chapters(absorbed, 3);
        long readerId = users.getLast();
        jdbc.sql("""
                INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                SELECT ?, novel_id, id, 'READING', now() FROM novel_editions WHERE novel_id = ?
                """).params(readerId, absorbed).update();
        jdbc.sql("INSERT INTO chapter_progress (user_id, chapter_id, is_read, read_at) VALUES (?, ?, true, now())")
                .params(readerId, followed.getFirst()).update();
        jdbc.sql("INSERT INTO chapter_favorite (user_id, chapter_id, favorited_at) VALUES (?, ?, now())")
                .params(readerId, followed.getLast()).update();
        jdbc.sql("INSERT INTO review (user_id, novel_id, rating, created_at, updated_at) VALUES (?, ?, 4, now(), now())")
                .params(readerId, absorbed).update();

        merge(ADMIN, kept, absorbed, 200);

        JsonNode resume = read(get("/api/progress/novels/" + absorbed + "/resume"));
        JsonNode summary = read(get("/api/progress/summary"));

        assertThat(resume.get("totalChapters").asInt()).isEqualTo(3);
        assertThat(resume.get("readChapters").asInt()).isOne();
        assertThat(summary.valueStream().filter(novel -> novel.get("novelId").asLong() == kept))
                .singleElement().satisfies(novel -> {
                    assertThat(novel.get("totalChapters").asLong()).isEqualTo(3);
                    assertThat(novel.get("readChapters").asLong()).isOne();
                });
        assertThat(read(get("/api/progress/novels/" + absorbed)).valueStream()
                .map(row -> row.get("chapterId").asLong())).containsExactly(followed.getFirst());
        assertThat(read(get("/api/favorites/novels/" + absorbed)).valueStream()
                .map(row -> row.get("chapterId").asLong())).containsExactly(followed.getLast());
        assertThat(read(get("/api/library/" + absorbed)).at("/novel/id").asLong()).isEqualTo(kept);
        assertThat(read(get("/api/library/" + absorbed)).get("totalChapters").asLong()).isEqualTo(3);
        assertThat(read(get("/api/novels/" + absorbed + "/reviews/summary")).get("count").asLong()).isOne();
        assertThat(read(get("/api/novels/" + absorbed + "/reviews/me")).get("rating").asInt()).isEqualTo(4);
        assertThat(read(get("/api/novels/" + absorbed + "/reviews")).get("content").size()).isOne();
        assertThat(read(get("/api/reading/novels/" + absorbed + "/chapter-list")).has("effective")).isTrue();
        assertThat(read(get("/api/novels/" + absorbed + "/comment-counts")).isObject()).isTrue();
    }

    @Test
    void aMergeAskedAgainAnswersTheSameMergeAndAnAbsorbedWorkTakesNoOther() throws Exception {
        long kept = work("Kept", null);
        long absorbed = work("Absorbed", null);
        long other = work("Other", null);

        JsonNode first = merge(ADMIN, kept, absorbed, 200);

        assertThat(merge(ADMIN, kept, absorbed, 200)).isEqualTo(first);
        assertThat(count("SELECT count(*) FROM work_merge WHERE absorbed_novel_id = ?", absorbed)).isOne();
        assertThat(code(merge(ADMIN, other, absorbed, 409))).isEqualTo("WORK_ABSORBED");
        assertThat(code(merge(ADMIN, absorbed, other, 409))).isEqualTo("WORK_ABSORBED");
        assertThat(code(merge(ADMIN, other, other, 400))).isEqualTo("WORK_MERGE_SAME_WORK");
        assertThat(code(merge(ADMIN, other, -1L, 400))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(merge(ADMIN, other, Long.MAX_VALUE, 404))).isEqualTo("NOVEL_NOT_FOUND");
        assertThat(code(merge(reader, other, kept, 403))).isEqualTo("ADMIN_ONLY");
    }

    @Test
    void theKeptWorkTakesTheSourceOfTheAbsorbedWorkButTwoWorksOfTheIngestionStayApart() throws Exception {
        long kept = work("Kept", null);
        long imported = work("Imported", 9_000_001L);
        long alsoImported = work("Also imported", 9_000_002L);

        merge(ADMIN, kept, imported, 200);

        assertThat(jdbc.sql("SELECT source_id FROM novels WHERE id = ?").param(kept).query(Long.class).single())
                .isEqualTo(9_000_001L);
        assertThat(code(merge(ADMIN, kept, alsoImported, 409))).isEqualTo("WORK_MERGE_TWO_SOURCES");
        assertThat(count("SELECT count(*) FROM novels WHERE id = ?", alsoImported)).isOne();
    }

    private JsonNode merge(String admin, long kept, long absorbed, int expected) throws Exception {
        MockHttpServletRequestBuilder request = post(MERGE).with(csrf()).with(user(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"keptNovelId\":%d,\"absorbedNovelId\":%d}".formatted(kept, absorbed));
        String body = mvc.perform(request).andExpect(status().is(expected)).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);

        return JSON.readTree(body);
    }

    private JsonNode read(MockHttpServletRequestBuilder request) throws Exception {
        String body = mvc.perform(request.with(user(reader))).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);

        return JSON.readTree(body);
    }

    private static String code(JsonNode error) {
        return error.get("code").asString();
    }

    private long count(String query, long id) {
        return jdbc.sql(query).param(id).query(Long.class).single();
    }

    private void member(String email) {
        String pseudo = "merge" + UUID.randomUUID().toString().substring(0, 8);

        users.add(jdbc.sql("INSERT INTO users(pseudo, email, created_at, updated_at) VALUES (?, ?, now(), now()) RETURNING id")
                .params(pseudo, email).query(Long.class).single());
    }

    /** A work and its edition; a source id makes it a work of the ingestion. */
    private long work(String title, @Nullable Long sourceId) {
        long id = jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels (title, author, description, status, source, source_id, created_at, updated_at)
                    VALUES (:title, 'Author', '', 'ONGOING', :source, :sourceId, now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'merge-' || id, 'en' FROM novel RETURNING novel_id
                """)
                .param("title", title)
                .param("source", sourceId == null ? null : "chikari", Types.VARCHAR)
                .param("sourceId", sourceId, Types.BIGINT)
                .query(Long.class).single();
        works.add(id);

        return id;
    }

    private List<Long> chapters(long work, int count) {
        return jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT novel_id, id, number, 'Chapter ' || number, 'Text', now(), now()
                FROM novel_editions, generate_series(1, ?) AS number WHERE novel_id = ? ORDER BY number RETURNING id
                """).params(count, work).query((row, number) -> row.getLong("id")).list();
    }

    private static List<Long> concat(List<Long> first, List<Long> second) {
        List<Long> all = new ArrayList<>(first);
        all.addAll(second);

        return all;
    }
}
