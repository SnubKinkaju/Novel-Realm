package com.novelrealm.module.ingestion.sync;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, IngestionLockService.class})
class IngestionLockServiceTest {

    @Autowired
    private IngestionLockService lock;

    @Test
    void skipsARunWhileAnotherHoldsTheLockThenReleasesIt() {
        AtomicBoolean innerRan = new AtomicBoolean();
        AtomicBoolean innerTook = new AtomicBoolean(true);

        boolean outerTook = lock.runIfFree(() -> innerTook.set(lock.runIfFree(() -> innerRan.set(true))));

        assertThat(outerTook).isTrue();
        assertThat(innerTook).isFalse();
        assertThat(innerRan).isFalse();
        assertThat(lock.runIfFree(() -> innerRan.set(true))).isTrue();
        assertThat(innerRan).isTrue();
    }
}
