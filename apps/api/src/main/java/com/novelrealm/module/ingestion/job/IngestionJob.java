package com.novelrealm.module.ingestion.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.novelrealm.module.ingestion.sync.IngestionProgressService;
import com.novelrealm.module.ingestion.sync.NovelSyncService;

/**
 * Runs the ingestion on its background thread, so that neither the admin endpoints nor the scheduler wait for it. It is
 * a bean of its own because {@code @Async} applies through a proxy, to calls that come from another bean only.
 */
@Component
class IngestionJob {

    private static final Logger log = LoggerFactory.getLogger(IngestionJob.class);

    private final NovelSyncService syncService;
    private final IngestionProgressService progress;

    IngestionJob(NovelSyncService syncService, IngestionProgressService progress) {
        this.syncService = syncService;
        this.progress = progress;
    }

    /** When another run holds the ingestion lock, the import leaves the queue undone. */
    @Async(IngestionConfig.INGESTION_EXECUTOR)
    public void launchImport(String slug) {
        if (!syncService.importExclusively(slug)) {
            progress.dequeue(slug);
            log.warn("Import of '{}' dropped: another ingestion holds the lock.", slug);
        }
    }

    @Async(IngestionConfig.INGESTION_EXECUTOR)
    public void launchFullSync() {
        syncService.runExclusively();
    }
}
