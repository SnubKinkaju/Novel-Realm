package com.novelrealm.module.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.merge.WorksMergedEvent;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, ReviewMergeListener.class})
class ReviewMergeListenerTest {

    private static final String EARLIER = "2026-12-01 10:00:00";
    private static final String LATER = "2026-12-02 10:00:00";

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ReviewMergeListener listener;

    private long kept;
    private long absorbed;

    @BeforeEach
    void works() {
        kept = work("kept");
        absorbed = work("absorbed");
    }

    @Test
    void aMemberWhoReviewedBothKeepsTheReviewTheyWroteLastWithoutThePostOfTheOther() {
        long critic = member("critic");
        long older = review(critic, kept, EARLIER);
        long newer = review(critic, absorbed, LATER);
        long olderPost = share(critic, kept, older);

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(reviewsOf(critic)).containsExactly(newer);
        assertThat(novelOf(newer)).isEqualTo(kept);
        assertThat(jdbc.sql("SELECT count(*) FROM social_post WHERE id = ?").param(olderPost).query(Long.class).single())
                .isZero();
    }

    @Test
    void aMemberWhoReviewedBothAtOnceKeepsTheReviewOfTheKeptWork() {
        long critic = member("tie");
        long ofKept = review(critic, kept, EARLIER);
        review(critic, absorbed, EARLIER);

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(reviewsOf(critic)).containsExactly(ofKept);
    }

    @Test
    void aReviewOfTheAbsorbedWorkAloneMovesToTheKeptWork() {
        long critic = member("alone");
        long newer = review(critic, kept, LATER);
        long other = review(member("other"), absorbed, EARLIER);

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(reviewsOf(critic)).containsExactly(newer);
        assertThat(novelOf(other)).isEqualTo(kept);
    }

    private List<Long> reviewsOf(long critic) {
        return jdbc.sql("SELECT id FROM review WHERE user_id = ?").param(critic)
                .query((row, number) -> row.getLong("id")).list();
    }

    private long novelOf(long review) {
        return jdbc.sql("SELECT novel_id FROM review WHERE id = ?").param(review).query(Long.class).single();
    }

    private long member(String pseudo) {
        return jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at)
                VALUES (?, ? || '@merge.test', now(), now()) RETURNING id
                """).params(pseudo, pseudo).query(Long.class).single();
    }

    private long work(String slug) {
        return jdbc.sql("""
                INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                VALUES (?, ?, 'Author', '', 'ONGOING', now(), now()) RETURNING id
                """).params(slug, slug).query(Long.class).single();
    }

    private long review(long critic, long work, String updatedAt) {
        return jdbc.sql("""
                INSERT INTO review (user_id, novel_id, rating, created_at, updated_at)
                VALUES (?, ?, 4, CAST(? AS timestamp), CAST(? AS timestamp)) RETURNING id
                """).params(critic, work, updatedAt, updatedAt).query(Long.class).single();
    }

    /** The post that shares the review in the feed. */
    private long share(long critic, long work, long review) {
        return jdbc.sql("""
                INSERT INTO social_post (author_id, kind, novel_id, review_id, rating)
                VALUES (?, 'REVIEW', ?, ?, 4) RETURNING id
                """).params(critic, work, review).query(Long.class).single();
    }
}
