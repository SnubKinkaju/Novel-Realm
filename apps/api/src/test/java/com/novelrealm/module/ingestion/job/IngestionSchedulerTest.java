package com.novelrealm.module.ingestion.job;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskRejectedException;

import com.novelrealm.module.ingestion.source.IngestionProperties;

@ExtendWith(MockitoExtension.class)
class IngestionSchedulerTest {

    private static final IngestionProperties.Source SOURCE_SETTINGS =
            new IngestionProperties.Source("https://source.invalid", "agent");

    @Mock
    private IngestionJob job;

    @Test
    void handsTheFullSyncToTheIngestionThreadWhenTheIngestionIsEnabled() {
        new IngestionScheduler(job, properties(true)).scheduledSync();

        verify(job).launchFullSync();
    }

    @Test
    void skipsTheRunWhenTheIngestionIsDisabled() {
        new IngestionScheduler(job, properties(false)).scheduledSync();

        verifyNoInteractions(job);
    }

    @Test
    void skipsTheRunWhenTheQueueOfTheIngestionThreadIsFull() {
        doThrow(new TaskRejectedException("full")).when(job).launchFullSync();

        assertThatCode(() -> new IngestionScheduler(job, properties(true)).scheduledSync()).doesNotThrowAnyException();
    }

    private static IngestionProperties properties(boolean enabled) {
        return new IngestionProperties(enabled, 0, 24, 10, true, 0, SOURCE_SETTINGS);
    }
}
