package com.novelrealm.module.ingestion.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.novelrealm.module.ingestion.sync.IngestionProgressService;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse.QueuedImport;
import com.novelrealm.module.ingestion.sync.NovelSyncService;

@ExtendWith(MockitoExtension.class)
class IngestionJobTest {

    @Mock
    private NovelSyncService syncService;

    private final IngestionProgressService progress = new IngestionProgressService();

    private IngestionJob job;

    @BeforeEach
    void createJob() {
        job = new IngestionJob(syncService, progress);
        progress.enqueue("saga");
    }

    @Test
    void leavesAQueuedImportToItsRun() {
        when(syncService.importExclusively("saga")).thenReturn(true);

        job.launchImport("saga");

        assertThat(progress.snapshot().queue()).extracting(QueuedImport::slug).containsExactly("saga");
    }

    @Test
    void dropsTheQueuedImportWhileAnotherRunHoldsTheLock() {
        when(syncService.importExclusively("saga")).thenReturn(false);

        job.launchImport("saga");

        assertThat(progress.snapshot().queue()).isEmpty();
    }

    @Test
    void runsTheFullSyncThroughItsLock() {
        job.launchFullSync();

        verify(syncService).runExclusively();
    }
}
