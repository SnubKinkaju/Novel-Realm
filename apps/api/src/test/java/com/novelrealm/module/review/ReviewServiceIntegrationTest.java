package com.novelrealm.module.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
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
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;

/**
 * Reviews saved and deleted in transactions that commit, one per call as in production: the test runs outside the
 * rolled-back transaction of a {@code @DataJpaTest}, and removes the reader and the novel it created, with their review.
 */
@DataJpaTest
@Import({PostgresContainerConfiguration.class, ReviewService.class, UserDirectoryService.class,
        WorkMergeLogService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReviewServiceIntegrationTest {

    private static final int CALLS = 20;
    private static final String DELETED = "deleted";

    @Autowired
    private ReviewService reviews;

    @Autowired
    private DataSource dataSource;

    @MockitoBean
    private NovelCatalogService novelCatalog;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String email = "reviewer-" + suffix + "@probe.test";
    private JdbcClient jdbc;
    private long novelId;

    @BeforeEach
    void createReaderAndNovel() {
        jdbc = JdbcClient.create(dataSource);
        jdbc.sql("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :email, 'LOCAL', now(), now())
                        """)
                .param("pseudo", "reviewer-" + suffix)
                .param("email", email)
                .update();
        novelId = jdbc.sql("""
                        INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                        VALUES (:slug, 'Title', 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id
                        """)
                .param("slug", "reviews-" + suffix)
                .query(Long.class)
                .single();
    }

    @AfterEach
    void removeReaderAndNovel() {
        jdbc.sql("DELETE FROM users WHERE email = :email").param("email", email).update();
        jdbc.sql("DELETE FROM novels WHERE slug = :slug").param("slug", "reviews-" + suffix).update();
    }

    @Test
    void firstReviewsOfOneNovelAtOnceAllSaveTheOneReview() throws Exception {
        List<Object> saved = atOnce(attempt -> reviews.upsert(email, novelId, new UpsertReviewRequest(4, null)));

        assertThat(saved).hasSize(CALLS).allMatch(ReviewResponse.class::isInstance);
        assertThat(reviewsOfNovel()).isOne();
    }

    @Test
    void savesAndDeletesOfOneReviewAtOnceEndEachWithoutAServerError() throws Exception {
        reviews.upsert(email, novelId, new UpsertReviewRequest(3, null));

        List<Object> outcomes = atOnce(attempt -> {
            if (attempt % 2 == 0) {
                return reviews.upsert(email, novelId, new UpsertReviewRequest(5, "Encore"));
            }

            reviews.deleteOwn(email, novelId);

            return DELETED;
        });

        assertThat(outcomes).hasSize(CALLS).allMatch(outcome -> outcome instanceof ReviewResponse
                || DELETED.equals(outcome) || outcome instanceof ReviewNotFoundException);
        assertThat(reviewsOfNovel()).isBetween(0L, 1L);
    }

    /** Starts the calls together and answers what each returned, or the exception it threw. */
    private List<Object> atOnce(IntFunction<Object> call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(CALLS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> calls = IntStream.range(0, CALLS).mapToObj(attempt -> pool.submit(() -> {
            start.await();

            try {
                return call.apply(attempt);
            } catch (RuntimeException exception) {
                return (Object) exception;
            }
        })).toList();

        List<Object> outcomes = new ArrayList<>();

        try {
            start.countDown();

            for (Future<Object> attempt : calls) {
                outcomes.add(attempt.get(30, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }

        return outcomes;
    }

    private long reviewsOfNovel() {
        return jdbc.sql("SELECT count(*) FROM review WHERE novel_id = :novel")
                .param("novel", novelId)
                .query(Long.class)
                .single();
    }
}
