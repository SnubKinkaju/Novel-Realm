package com.novelrealm.module.sync.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.sync.cover.SyncCoverService;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, SyncBatchPurgeJob.class})
class SyncBatchPurgeJobTest {

    @Autowired
    private SyncBatchPurgeJob job;

    @Autowired
    private JdbcClient jdbc;

    @MockitoBean
    private SyncCoverService covers;

    @Test
    void forgetsTheBatchesOlderThanTwoWeeksAndTheCoversNoNovelNames() {
        long member = jdbc.sql("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES ('reader', 'reader@purge.test', 'LOCAL', now(), now()) RETURNING id
                """).query(Long.class).single();
        UUID old = UUID.randomUUID();
        UUID recent = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO sync_batch (user_id, batch_id, device_id, applied_at)
                VALUES (:member, :old, :device, now() - INTERVAL '15 days'),
                       (:member, :recent, :device, now() - INTERVAL '13 days')
                """).param("member", member).param("old", old).param("recent", recent)
                .param("device", UUID.randomUUID()).update();

        job.purge();

        List<UUID> kept = jdbc.sql("SELECT batch_id FROM sync_batch WHERE user_id = :member").param("member", member)
                .query((row, index) -> row.getObject("batch_id", UUID.class)).list();
        assertThat(kept).containsExactly(recent);
        verify(covers).purgeUnnamed();
    }
}
