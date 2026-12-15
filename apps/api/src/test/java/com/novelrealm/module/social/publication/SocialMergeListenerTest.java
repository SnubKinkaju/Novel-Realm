package com.novelrealm.module.social.publication;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.merge.WorksMergedEvent;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, SocialMergeListener.class})
class SocialMergeListenerTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private SocialMergeListener listener;

    private long kept;
    private long absorbed;

    @BeforeEach
    void works() {
        kept = work("kept");
        absorbed = work("absorbed");
    }

    @Test
    void aMemberWhoShowcasedBothKeepsTheKeptWorkAtItsPlace() {
        long member = member("both");
        showcase(member, 1, absorbed);
        showcase(member, 2, kept);

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(showcaseOf(member)).containsExactly(Map.of("position", 2, "novel_id", kept));
    }

    @Test
    void theShowcasesAndThePostsOfTheAbsorbedWorkMoveToTheKeptWork() {
        long member = member("alone");
        showcase(member, 3, absorbed);
        long post = jdbc.sql("INSERT INTO social_post (author_id, kind, novel_id, body) VALUES (?, 'NOTE', ?, 'Hi') RETURNING id")
                .params(member, absorbed).query(Long.class).single();

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(showcaseOf(member)).containsExactly(Map.of("position", 3, "novel_id", kept));
        assertThat(jdbc.sql("SELECT novel_id FROM social_post WHERE id = ?").param(post).query(Long.class).single())
                .isEqualTo(kept);
    }

    private List<Map<String, @Nullable Object>> showcaseOf(long member) {
        return jdbc.sql("SELECT position::int AS position, novel_id FROM social_showcase WHERE user_id = ?")
                .param(member).query().listOfRows();
    }

    private void showcase(long member, int position, long work) {
        jdbc.sql("INSERT INTO social_showcase (user_id, position, novel_id) VALUES (?, ?, ?)")
                .params(member, position, work).update();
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
}
