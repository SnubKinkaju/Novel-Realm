package com.novelrealm.module.ingestion.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.DefaultUriBuilderFactory;
import org.springframework.web.util.UriBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.ingestion.sync.NovelSyncService;

/**
 * A novel of chikari that the ingestion stores and the app reports, through the Chikari source of each side, is one
 * work, whichever comes first; the chapters stay with the side that stored them first, and a page the ingestion has not
 * imported, adult ones its discovery leaves out included, takes its chapters from the reports.
 */
@SpringBootTest(properties = "novelrealm.ingestion.delay-ms=0")
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class IngestedSheetGateTest {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final String SHEETS = "/api/sheets";

    /** Chapter 1 and 2 have a text, 2.5 a decimal number the ingestion leaves out, and 3 is locked. */
    private static final String CHAPTER_LIST = """
            {"items": [{"number": 3, "title": "Three"}, {"number": "2.5", "title": "Interlude"},
                       {"number": "2.00", "title": "Two"}, {"number": 1, "title": "One"}], "total": 4}
            """;

    @Autowired private JdbcClient jdbc;
    @Autowired private MockMvc mvc;
    @Autowired private NovelSyncService ingestion;

    @MockitoBean private ChikariClient chikari;

    private final List<Long> works = new ArrayList<>();
    private final Map<String, Long> sourceIds = new HashMap<>();
    private String reader;
    private long readerId;

    @BeforeEach
    void prepare() {
        reader = "reader-" + UUID.randomUUID().toString().substring(0, 8) + "@ingested.test";
        readerId = jdbc.sql("INSERT INTO users(pseudo, email, created_at, updated_at) VALUES (?, ?, now(), now()) "
                        + "RETURNING id")
                .params("ingested" + UUID.randomUUID().toString().substring(0, 8), reader)
                .query(Long.class).single();
        when(chikari.get(any(), anyString())).thenAnswer(call -> answer(call.getArgument(0)));
    }

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM novels WHERE id IN (:ids)").param("ids", works).update();
        jdbc.sql("DELETE FROM users WHERE id = ?").param(readerId).update();
    }

    @Test
    void aNovelTheIngestionStoredStaysOneWorkWhenTheAppReportsItsPage() throws Exception {
        long novel = ingest("shadow-slave", 9_100_001L);
        List<Long> stored = chapterIds(novel);

        JsonNode report = report("shadow-slave", 200);

        assertThat(report.get("novelId").asLong()).isEqualTo(novel);
        assertThat(report.get("created").asBoolean()).isFalse();
        assertThat(report.get("added").asInt()).isZero();
        assertThat(report.get("chapters").valueStream().map(chapter -> chapter.get("id").asLong()).toList())
                .containsExactlyElementsOf(stored);
        assertThat(count("SELECT count(*) FROM novel_editions WHERE source = 'chikari' AND address = ?",
                "/novels/shadow-slave")).isOne();
        assertThat(count("SELECT count(*) FROM chapters WHERE novel_id = ?", novel)).isEqualTo(2);
        assertThat(jdbc.sql("SELECT title FROM novels WHERE id = ?").param(novel).query(String.class).single())
                .isEqualTo("Shadow Slave");
    }

    @Test
    void aPageTheIngestionHasNotImportedTakesItsChaptersFromTheReportsWhileItImportsTheSource() throws Exception {
        ingest("shadow-slave", 9_100_001L);

        JsonNode report = report("lord-of-mysteries", 201);
        works.add(report.get("novelId").asLong());

        assertThat(report.get("added").asInt()).isEqualTo(4);
        assertThat(report.get("chapters").valueStream().map(chapter -> chapter.get("address").asString()).toList())
                .containsExactly("/novels/lord-of-mysteries/1", "/novels/lord-of-mysteries/2",
                        "/novels/lord-of-mysteries/2.5", "/novels/lord-of-mysteries/3");
    }

    @Test
    void aNovelTheAppReportedFirstIsTheWorkTheIngestionAdoptsAndKeepsItsReportedChapters() throws Exception {
        ingest("shadow-slave", 9_100_001L);
        JsonNode report = report("lord-of-mysteries", 201);
        long reported = report.get("novelId").asLong();
        works.add(reported);
        List<Long> stored = chapterIds(reported);

        long adopted = ingest("lord-of-mysteries", 9_100_002L);
        long checkedByIngestion = count(
                "SELECT count(*) FROM novel_editions WHERE novel_id = ? AND last_checked_at IS NOT NULL", reported);
        JsonNode later = report("lord-of-mysteries", 200, List.of("1", "2", "2.5", "3", "4"));

        assertThat(adopted).isEqualTo(reported);
        assertThat(count("SELECT count(*) FROM novel_editions WHERE novel_id = ?", reported)).isOne();
        assertThat(chapterIds(reported)).startsWith(stored.toArray(Long[]::new)).hasSize(5);
        assertThat(count("SELECT count(*) FROM chapters WHERE novel_id = ? AND content <> ''", reported)).isZero();
        assertThat(checkedByIngestion).isZero();
        assertThat(later.get("added").asInt()).isOne();
    }

    @Test
    void aPageReportedWithoutChaptersTakesThoseTheIngestionStoresOnceItAdoptsIt() throws Exception {
        JsonNode report = report("lord-of-mysteries", 201, List.of());
        long reported = report.get("novelId").asLong();
        works.add(reported);

        ingest("lord-of-mysteries", 9_100_002L);
        JsonNode later = report("lord-of-mysteries", 200);

        assertThat(later.get("added").asInt()).isZero();
        assertThat(jdbc.sql("SELECT address FROM chapters WHERE novel_id = ? ORDER BY chapter_number")
                .param(reported).query(String.class).list())
                .containsExactly("/novels/lord-of-mysteries/1", "/novels/lord-of-mysteries/2");
    }

    @Test
    void anAdultNovelTheDiscoveryLeavesOutKeepsTakingItsChaptersFromTheReports() throws Exception {
        ingest("shadow-slave", 9_100_001L);
        JsonNode report = report("adult-tale", 201);
        long reported = report.get("novelId").asLong();
        works.add(reported);

        ingestion.runExclusively();
        JsonNode later = report("adult-tale", 200, List.of("1", "2", "2.5", "3", "4"));

        assertThat(count("SELECT count(*) FROM novels WHERE id = ? AND source IS NULL", reported)).isOne();
        assertThat(later.get("added").asInt()).isOne();
        assertThat(chapterIds(reported)).hasSize(5);
    }

    /** Imports the novel as the ingestion does, from what chikari answers, and returns its work. */
    private long ingest(String slug, long sourceId) {
        sourceIds.put(slug, sourceId);
        assertThat(ingestion.importExclusively(slug)).isTrue();

        long work = jdbc.sql("SELECT id FROM novels WHERE source = 'chikari' AND source_id = ?").param(sourceId)
                .query(Long.class).single();
        works.add(work);

        return work;
    }

    /** Reports the page of the novel as the app reads it on chikari, its four chapters with it. */
    private JsonNode report(String slug, int expected) throws Exception {
        return report(slug, expected, List.of("1", "2", "2.5", "3"));
    }

    /** Reports the page of the novel as the app reads it on chikari, with the chapters of these numbers. */
    private JsonNode report(String slug, int expected, List<String> numbers) throws Exception {
        String page = "/novels/" + slug;
        String chapters = numbers.stream()
                .map(number -> """
                        {"address": "%s/%s", "name": "Chapter %s", "number": %s}""".formatted(page, number, number,
                        number))
                .collect(Collectors.joining(", "));
        String body = """
                {"source": "chikari", "address": "https://chikari.moe%s", "language": "en",
                 "title": "Renamed by the site", "chapters": [%s]}
                """.formatted(page, chapters);
        String answer = mvc.perform(post(SHEETS).with(csrf()).with(user(reader))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expected))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        return JSON.readTree(answer);
    }

    private List<Long> chapterIds(long novel) {
        return jdbc.sql("SELECT id FROM chapters WHERE novel_id = ? ORDER BY chapter_number").param(novel)
                .query((row, number) -> row.getLong("id")).list();
    }

    private long count(String query, Object parameter) {
        return jdbc.sql(query).param(parameter).query(Long.class).single();
    }

    /** What chikari answers at the address the adapter asks for; its catalogue lists one adult novel. */
    private JsonNode answer(Function<UriBuilder, URI> request) {
        String path = request.apply(new DefaultUriBuilderFactory("https://chikari.moe").builder()).getPath();

        if (path.startsWith("/api/series")) {
            return JSON.readTree("""
                    {"items": [{"id": 9100003, "slug": "adult-tale", "title": "Adult tale", "is_nsfw": true}],
                     "total": 1}
                    """);
        }

        String[] segments = path.substring("/api/novels/".length()).split("/", -1);
        String slug = segments[0];

        if (segments.length == 1) {
            return JSON.readTree("""
                    {"id": %d, "slug": "%s", "title": "Shadow Slave", "status": "releasing", "chapter_count": 4,
                     "latest_number": 3, "authors": [{"name": "Guiltythree", "role": "author"}],
                     "genres": [{"name": "Fantasy"}]}
                    """.formatted(sourceIds.get(slug), slug));
        }

        if (segments.length == 2) {
            return JSON.readTree(CHAPTER_LIST);
        }

        boolean locked = segments[2].equals("3");

        return JSON.readTree("""
                {"number": %s, "title": "Chapter", "body": "%s", "locked": %b}
                """.formatted(segments[2], locked ? "" : "Text of chapter " + segments[2], locked));
    }
}
