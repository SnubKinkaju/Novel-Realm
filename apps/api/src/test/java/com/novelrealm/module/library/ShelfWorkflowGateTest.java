package com.novelrealm.module.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.novelrealm.PostgresContainerConfiguration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class ShelfWorkflowGateTest {
    private final JdbcClient jdbc;
    private final MockMvc mvc;
    private final ObjectMapper mapper;
    private final PlatformTransactionManager transactions;

    @Autowired
    ShelfWorkflowGateTest(JdbcClient jdbc, MockMvc mvc, ObjectMapper mapper, PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.mvc = mvc;
        this.mapper = mapper;
        this.transactions = transactions;
    }

    private String email;
    private long reader;
    private long novel;
    private long shelf;
    private long secondNovel;

    @BeforeEach
    void seed() {
        email = UUID.randomUUID() + "@example.test";
        reader = jdbc.sql("INSERT INTO users(pseudo,email,created_at,updated_at) VALUES (?,?,now(),now()) RETURNING id")
                .param(email.substring(0,12)).param(email).query(Long.class).single();
        novel = jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels(title,author,description,status,created_at,updated_at)
                    VALUES ('Dune','Herbert','Desert','ONGOING',now(),now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """).query(Long.class).single();
        shelf = jdbc.sql("INSERT INTO categories(user_id,name) VALUES (?,'Classics') RETURNING id")
                .param(reader).query(Long.class).single();
    }

    @AfterEach
    void deleteFixtures() {
        jdbc.sql("DELETE FROM users WHERE id=?").param(reader).update();
        jdbc.sql("DELETE FROM novels WHERE id IN (?,?)").param(novel).param(secondNovel).update();
    }

    private JsonNode request(String method, String path, String json, int status) throws Exception {
        var builder = MockMvcRequestBuilders.request(org.springframework.http.HttpMethod.valueOf(method), path)
                .with(user(email)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json);
        var response = mvc.perform(builder).andReturn().getResponse();

        assertThat(response.getStatus()).as("%s %s: %s", method, path, response.getContentAsString()).isEqualTo(status);

        return response.getContentAsString().isBlank() ? mapper.createObjectNode() : mapper.readTree(response.getContentAsString());
    }

    @Test
    void legacyFilingCreatesAPlannedFollowAndPreservesAnExplicitLaterStatus() throws Exception {
        String legacy = "/api/categories/" + shelf + "/novels";
        String entry = "/api/library/" + novel;
        request("POST", legacy, "{\"novelId\":" + novel + "}", 200);
        var first = request("GET", entry, "", 200);
        assertThat(first.get("status").asString()).isEqualTo("PLAN_TO_READ");
        request("PATCH", entry, "{\"status\":\"PAUSED\"}", 200);
        request("POST", legacy, "{\"novelId\":" + novel + "}", 200);
        var repeated = request("PUT", entry, "{}", 200);
        assertThat(repeated.get("status").asString()).isEqualTo("PAUSED");
        assertThat(repeated.get("addedAt")).isEqualTo(first.get("addedAt"));
        assertThat(repeated.get("categoryIds").size()).isEqualTo(1);
    }

    @Test
    void askingAndCancellingLeavesNoFollowAndExplicitEmptyPlacementIsUnshelved() throws Exception {
        request("PUT", "/api/library/preferences", "{\"mode\":\"ASK\"}", 200);
        String entry = "/api/library/" + novel;
        var ask = request("PUT", entry, "{}", 409);
        assertThat(ask.get("code").asString()).isEqualTo("CATEGORY_SELECTION_REQUIRED");
        request("GET", entry, "", 404);
        var added = request("PUT", entry, "{\"placement\":{\"categoryIds\":[],\"newCategoryNames\":[]}}", 200);
        assertThat(added.get("categoryIds").isEmpty()).isTrue();
        var result = request("GET", "/api/library/items?scope=UNCATEGORIZED&q=herbert", "", 200);
        assertThat(result.at("/items/totalElements").asLong()).isEqualTo(1);
    }

    @Test
    void ownedNamesAreReusableAndReordersDetectStaleEdits() throws Exception {
        String shelves = "/api/categories/summary";
        String original = request("GET", shelves, "", 200).get("shelfVersion").asString();
        String create = "{\"expectedShelfVersion\":\"" + original + "\"}";
        var other = request("PUT", "/api/categories/by-name?name=Fantasy", create, 200);
        assertThat(request("PUT", "/api/categories/by-name?name=Fantasy", create, 200)).isEqualTo(other);
        String order = "{\"categoryIds\":[" + other.get("id").asLong() + "," + shelf + "],\"expectedShelfVersion\":\"%s\"}";
        request("PUT", "/api/categories/order", order.formatted(original), 409);
        var version = request("GET", shelves, "", 200).get("shelfVersion").asString();
        var sorted = request("PUT", "/api/categories/order", order.formatted(version), 200);
        assertThat(sorted.at("/categories/0/name").asString()).isEqualTo("Fantasy");
        assertThat(request("PUT", "/api/categories/order", order.formatted(version), 200)).isEqualTo(sorted);
    }

    @Test
    void batchMembershipAndRemovalCanBeRepeatedAndRetainProgress() throws Exception {
        var entry = request("PUT", "/api/library/" + novel, "{}", 200);
        String selected = "{\"novelId\":" + novel + ",\"membershipVersion\":\"" + entry.get("membershipVersion").asString() + "\"}";
        String body = "{\"entries\":[" + selected + "],\"presentCategoryIds\":[" + shelf + "],\"absentCategoryIds\":[]}";
        var result = request("PUT", "/api/library/batch/categories", body, 200);
        assertThat(request("PUT", "/api/library/batch/categories", body, 200)).isEqualTo(result);
        var version = result.at("/0/membershipVersion").asString();
        var removal = "{\"entries\":[{\"novelId\":" + novel + ",\"membershipVersion\":\"" + version + "\"}]}";
        request("PUT", "/api/library/batch/removals", removal, 204);
        request("PUT", "/api/library/batch/removals", removal, 204);
        assertThat(jdbc.sql("SELECT count(*) FROM category_novel WHERE user_id=?").param(reader).query(Long.class).single()).isZero();
    }

    @Test
    void filingFirstPreservesTheMembershipUntilTheReaderConfirmsDeletion() throws Exception {
        String path = "/api/categories/" + shelf;
        race(() -> request("POST", path + "/novels", "{\"novelId\":" + novel + "}", 200),
                () -> request("DELETE", path + "?onlyIfEmpty=true", "", 409));

        assertThat(request("GET", path, "", 200).at("/novels/0/id").asLong()).isEqualTo(novel);
        request("DELETE", path, "", 204);
        request("GET", path, "", 404);
    }

    @Test
    void deletionFirstPreventsFilingIntoTheDeletedShelf() throws Exception {
        String path = "/api/categories/" + shelf;
        race(() -> request("DELETE", path + "?onlyIfEmpty=true", "", 204),
                () -> request("POST", path + "/novels", "{\"novelId\":" + novel + "}", 404));

        request("GET", path, "", 404);
        request("GET", "/api/library/" + novel, "", 404);
    }

    private void race(Callable<JsonNode> first, Callable<JsonNode> second) throws Exception {
        try (var worker = Executors.newSingleThreadExecutor()) {
            var transaction = transactions.getTransaction(new DefaultTransactionDefinition());

            try {
                first.call();
                var waiting = worker.submit(second);
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);

                while (!jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM pg_locks WHERE NOT granted
                        AND pg_backend_pid() = ANY(pg_blocking_pids(pid)))
                        """).query(Boolean.class).single()) {
                    if (waiting.isDone() || System.nanoTime() > deadline) {
                        throw new AssertionError("The second writer did not wait for the first transaction");
                    }

                    Thread.sleep(10);
                }

                transactions.commit(transaction);
                waiting.get(10, TimeUnit.SECONDS);
            } finally {
                if (!transaction.isCompleted()) {
                    transactions.rollback(transaction);
                }
            }
        }
    }

    @Test
    void concurrentAddsReturnOneFollowAndOneCopyOfTheDraftShelf() throws Exception {
        var version = request("GET", "/api/categories/summary", "", 200).get("shelfVersion").asString();
        String body = """
                {"expectedShelfVersion":"%s","placement":{"categoryIds":[],"newCategoryNames":["Voyages"]}}
                """.formatted(version);
        var ready = new CountDownLatch(2);
        Callable<JsonNode> add = () -> {
            ready.countDown();

            if (!ready.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Second reader did not arrive");
            }

            return request("PUT", "/api/library/" + novel, body, 200);
        };

        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = pool.invokeAll(List.of(add, add), 10, TimeUnit.SECONDS);
            assertThat(results.getFirst().get()).isEqualTo(results.getLast().get());
        }

        var summary = request("GET", "/api/categories/summary", "", 200);
        assertThat(summary.get("allCount").asInt()).isEqualTo(1);
        assertThat(summary.get("categories").size()).isEqualTo(2);
    }

    @Test
    void aStaleEntryAbortsTheWholeBatch() throws Exception {
        secondNovel = secondBook();
        var first = request("PUT", "/api/library/" + novel, "{}", 200);
        request("PUT", "/api/library/" + secondNovel, "{}", 200);
        var command = """
                {"entries":[{"novelId":%d,"membershipVersion":"%s"},{"novelId":%d,"membershipVersion":"stale"}],
                 "presentCategoryIds":[%d],"absentCategoryIds":[]}
                """.formatted(novel, first.get("membershipVersion").asString(), secondNovel, shelf);
        var conflict = request("PUT", "/api/library/batch/categories", command, 409);

        assertThat(conflict.get("code").asString()).isEqualTo("STALE_SELECTION");
        var page = request("GET", "/api/library/items?scope=CATEGORY&categoryId=" + shelf, "", 200);
        assertThat(page.get("scopeTotal").asLong()).isZero();
    }

    private long secondBook() {
        return jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels(title,author,description,status,created_at,updated_at)
                    VALUES ('Emma','Austen','England','COMPLETED',now(),now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """).query(Long.class).single();
    }

    @Test
    void bothGenerationsSortByAdditionDateThenTitleAndSearchTreatsWildcardsLiterally() throws Exception {
        secondNovel = secondBook();
        String shelfPath = "/api/categories/" + shelf;
        String browse = "/api/library/items?scope=CATEGORY&categoryId=" + shelf;

        for (long id : List.of(novel, secondNovel)) {
            request("POST", shelfPath + "/novels", "{\"novelId\":" + id + "}", 200);
        }

        jdbc.sql("UPDATE library_entry SET added_at='2025-01-01' WHERE user_id=? AND novel_id=?")
                .param(reader).param(novel).update();
        assertThat(request("GET", browse, "", 200).at("/items/content/0/novel/title").asString()).isEqualTo("Emma");

        jdbc.sql("UPDATE library_entry SET added_at='2025-01-01' WHERE user_id=?").param(reader).update();
        assertThat(request("GET", browse, "", 200).at("/items/content/0/novel/title").asString()).isEqualTo("Dune");
        assertThat(request("GET", shelfPath, "", 200).at("/novels/0/title").asString()).isEqualTo("Dune");
        var filtered = request("GET", browse + "&q=_", "", 200);
        assertThat(filtered.at("/items/totalElements").asLong()).isZero();
        assertThat(filtered.get("scopeTotal").asLong()).isEqualTo(2);
    }

    @Test
    void theResumeRailUsesTheRealOpeningAndTheDetailPagesTarget() throws Exception {
        request("PUT", "/api/library/" + novel, "{}", 200);
        long chapter = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number,title,content,created_at,updated_at)
                SELECT novel_id, id, 7,'Seven','Text',now(),now()
                FROM novel_editions WHERE novel_id = ? RETURNING id
                """).param(novel).query(Long.class).single();
        var preview = request("POST", "/api/progress/novels/mark-read/preview", "{\"novelIds\":[" + novel + "]}", 200);
        assertThat(preview.get("unreadChapters").asInt()).isEqualTo(1);
        assertThat(request("GET", "/api/progress/resume", "", 200).isEmpty()).isTrue();
        String progress = "/api/progress/chapters/" + chapter;
        request("PUT", progress + "/open", "", 204);
        request("PUT", progress + "/position", "{\"percent\":42}", 200);
        var rail = request("GET", "/api/progress/resume", "", 200);
        var detail = request("GET", "/api/progress/novels/" + novel + "/resume", "", 200);
        assertThat(rail.at("/0/resume")).isEqualTo(detail);
        assertThat(detail.at("/target/scrollPosition").asInt()).isEqualTo(42);
        request("DELETE", "/api/library/" + novel, "", 204);
        assertThat(request("GET", "/api/progress/resume", "", 200).isEmpty()).isTrue();
        assertThat(request("GET", "/api/progress/resume?scope=ALL_READINGS", "", 200).size()).isEqualTo(1);
    }
}
