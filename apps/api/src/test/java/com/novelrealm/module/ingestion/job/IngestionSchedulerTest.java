package com.novelrealm.module.ingestion.job;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.novelrealm.module.ingestion.source.IngestionProperties;
import com.novelrealm.module.ingestion.sync.NovelSyncService;

@ExtendWith(MockitoExtension.class)
class IngestionSchedulerTest {

    private static final IngestionProperties.Source SOURCE_SETTINGS =
            new IngestionProperties.Source("https://source.invalid", "agent");

    @Mock
    private NovelSyncService syncService;

    @Test
    void runsTheFullSyncWhenTheIngestionIsEnabled() {
        new IngestionScheduler(syncService, properties(true)).scheduledSync();

        verify(syncService).runExclusively();
    }

    @Test
    void skipsTheRunWhenTheIngestionIsDisabled() {
        new IngestionScheduler(syncService, properties(false)).scheduledSync();

        verifyNoInteractions(syncService);
    }

    private static IngestionProperties properties(boolean enabled) {
        return new IngestionProperties(enabled, 0, 24, 10, true, 0, SOURCE_SETTINGS);
    }
}
