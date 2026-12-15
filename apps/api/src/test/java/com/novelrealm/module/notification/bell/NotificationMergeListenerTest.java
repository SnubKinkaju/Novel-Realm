package com.novelrealm.module.notification.bell;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.merge.WorksMergedEvent;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, NotificationMergeListener.class})
class NotificationMergeListenerTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private NotificationMergeListener listener;

    @Test
    void theNotificationsOfTheAbsorbedWorkLeadToTheKeptWork() {
        long kept = work("kept");
        long absorbed = work("absorbed");
        long member = jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at)
                VALUES ('bell', 'bell@merge.test', now(), now()) RETURNING id
                """).query(Long.class).single();
        long bell = jdbc.sql("""
                INSERT INTO notification (user_id, type, novel_id, created_at)
                VALUES (?, 'NEW_CHAPTER', ?, now()) RETURNING id
                """).params(member, absorbed).query(Long.class).single();

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(jdbc.sql("SELECT novel_id FROM notification WHERE id = ?").param(bell).query(Long.class).single())
                .isEqualTo(kept);
    }

    private long work(String slug) {
        return jdbc.sql("""
                INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                VALUES (?, ?, 'Author', '', 'ONGOING', now(), now()) RETURNING id
                """).params(slug, slug).query(Long.class).single();
    }
}
