package com.novelrealm.module.ingestion.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.novelrealm.module.ingestion.source.IngestionProperties;
import com.novelrealm.module.ingestion.sync.NovelSyncService;

/** Starts a full run at the time of {@code novelrealm.ingestion.cron}, when the ingestion is enabled. */
@Component
class IngestionScheduler {

    private static final Logger log = LoggerFactory.getLogger(IngestionScheduler.class);

    private final NovelSyncService syncService;
    private final IngestionProperties properties;

    IngestionScheduler(NovelSyncService syncService, IngestionProperties properties) {
        this.syncService = syncService;
        this.properties = properties;
    }

    @Scheduled(cron = "${novelrealm.ingestion.cron:0 0 3 * * *}")
    void scheduledSync() {
        if (!properties.enabled()) {
            log.debug("Ingestion disabled (novelrealm.ingestion.enabled=false): run skipped.");

            return;
        }

        syncService.runExclusively();
    }
}
