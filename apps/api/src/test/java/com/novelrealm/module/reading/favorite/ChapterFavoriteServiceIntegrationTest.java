package com.novelrealm.module.reading.favorite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

/**
 * Adds and removes that commit, each in a transaction of its own as in production: the test runs outside the rolled-back
 * transaction of a {@code @DataJpaTest}, and deletes the reader and the novel it created, whose bookmarks go with them.
 */
@DataJpaTest
@Import({PostgresContainerConfiguration.class, ChapterFavoriteService.class, UserDirectoryService.class,
        WorkMergeLogService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ChapterFavoriteServiceIntegrationTest {

    private static final int CALLS = 20;
    private static final String REMOVED = "removed";

    @Autowired
    private ChapterFavoriteService favorites;

    @Autowired
    private DataSource dataSource;

    @MockitoBean
    private ChapterCatalogService chapterCatalog;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String email = "bookmarker-" + suffix + "@probe.test";
    private JdbcClient jdbc;
    private long chapterId;

    @BeforeEach
    void createReaderAndChapter() {
        jdbc = JdbcClient.create(dataSource);
        jdbc.sql("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :email, 'LOCAL', now(), now())
                        """)
                .param("pseudo", "bookmarker-" + suffix)
                .param("email", email)
                .update();
        chapterId = jdbc.sql("""
                        WITH novel AS (
                            INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                            VALUES (:slug, 'Title', 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id),
                        edition AS (
                            INSERT INTO novel_editions (novel_id, source, address, language)
                            SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id, id)
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                        SELECT novel_id, id, 1, 'Chapter', 'Text', now(), now() FROM edition RETURNING id
                        """)
                .param("slug", "bookmarks-" + suffix)
                .query(Long.class)
                .single();
        when(chapterCatalog.requireChapter(chapterId))
                .thenReturn(new ChapterResponse(chapterId, 1L, 1L, 1, "Chapter", null, Instant.EPOCH));
    }

    @AfterEach
    void removeReaderAndNovel() {
        jdbc.sql("DELETE FROM users WHERE email = :email").param("email", email).update();
        jdbc.sql("DELETE FROM novels WHERE slug = :slug").param("slug", "bookmarks-" + suffix).update();
    }

    @Test
    void addsOfOneChapterAtOnceAllAnswerTheOneBookmark() throws Exception {
        List<Object> additions = atOnce(() -> favorites.add(email, chapterId));

        assertThat(additions).allMatch(ChapterFavoriteService.FavoriteAddition.class::isInstance);
        assertThat(additions).map(ChapterFavoriteService.FavoriteAddition.class::cast)
                .allMatch(addition -> addition.favorite().chapterId().equals(chapterId))
                .filteredOn(ChapterFavoriteService.FavoriteAddition::created)
                .hasSize(1);
        assertThat(bookmarks()).isOne();
    }

    @Test
    void removesOfOneBookmarkAtOnceDeleteItOnceAndAnswerNotFoundToTheOthers() throws Exception {
        favorites.add(email, chapterId);

        List<Object> removals = atOnce(() -> {
            favorites.remove(email, chapterId);

            return REMOVED;
        });

        assertThat(removals).filteredOn(REMOVED::equals).hasSize(1);
        assertThat(removals).filteredOn(removal -> !REMOVED.equals(removal))
                .hasSize(CALLS - 1)
                .allMatch(ChapterFavoriteNotFoundException.class::isInstance);
        assertThat(bookmarks()).isZero();
    }

    /** Starts the calls together and answers what each returned, or the exception it threw. */
    private List<Object> atOnce(Callable<Object> call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(CALLS);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Object> outcome = () -> {
            start.await();

            try {
                return call.call();
            } catch (RuntimeException exception) {
                return exception;
            }
        };

        List<Object> outcomes = new ArrayList<>();

        try {
            List<Future<Object>> calls = IntStream.range(0, CALLS).mapToObj(attempt -> pool.submit(outcome)).toList();
            start.countDown();

            for (Future<Object> attempt : calls) {
                outcomes.add(attempt.get(30, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }

        return outcomes;
    }

    private long bookmarks() {
        return jdbc.sql("SELECT count(*) FROM chapter_favorite WHERE chapter_id = :chapter")
                .param("chapter", chapterId)
                .query(Long.class)
                .single();
    }
}
