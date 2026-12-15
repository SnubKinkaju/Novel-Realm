package com.novelrealm.module.catalog.merge;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, WorkMergeLogService.class})
class WorkMergeLogServiceTest {

    private static final long KEPT = 9_100L;
    private static final long ABSORBED = 9_200L;
    private static final long FIRST_ABSORBED = 9_300L;

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private WorkMergeLogService mergeLog;

    @Test
    void keepsTheMergeThatAbsorbedAWork() {
        long admin = admin();

        WorkMergeResponse recorded = mergeLog.record(KEPT, ABSORBED, "Saga", admin);
        entities.clear();

        assertThat(mergeLog.mergeThatAbsorbed(ABSORBED)).contains(recorded);
        assertThat(recorded.mergedBy()).isEqualTo(admin);
        assertThat(mergeLog.mergeThatAbsorbed(KEPT)).isEmpty();
    }

    @Test
    void anAbsorbedIdLeadsToTheWorkAtTheEndOfItsMerges() {
        long admin = admin();
        mergeLog.record(ABSORBED, FIRST_ABSORBED, "First", admin);
        mergeLog.record(KEPT, ABSORBED, "Second", admin);

        assertThat(mergeLog.currentWorkOf(FIRST_ABSORBED)).isEqualTo(KEPT);
        assertThat(mergeLog.currentWorkOf(ABSORBED)).isEqualTo(KEPT);
        assertThat(mergeLog.currentWorkOf(KEPT)).isEqualTo(KEPT);
    }

    private long admin() {
        return ((Number) entities.getEntityManager().createNativeQuery("""
                        INSERT INTO users (pseudo, email, created_at, updated_at)
                        VALUES ('curator', 'curator@merge.test', now(), now()) RETURNING id
                        """).getSingleResult()).longValue();
    }
}
