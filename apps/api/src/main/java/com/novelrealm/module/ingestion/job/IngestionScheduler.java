package com.novelrealm.module.ingestion.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.novelrealm.module.ingestion.source.IngestionProperties;

/**
 * Starts a full run at the time of {@code novelrealm.ingestion.cron}, when the ingestion is enabled. The run goes to
 * the ingestion thread: it lasts hours, and on the scheduler it would hold back the other scheduled jobs, the heartbeat
 * of the streams among them.
 */
@Component
class IngestionScheduler {

    private static final Logger log = LoggerFactory.getLogger(IngestionScheduler.class);

    private final IngestionJob job;
    private final IngestionProperties properties;

    IngestionScheduler(IngestionJob job, IngestionProperties properties) {
        this.job = job;
        this.properties = properties;
    }

    @Scheduled(cron = "${novelrealm.ingestion.cron:0 0 3 * * *}")
    void scheduledSync() {
        if (!properties.enabled()) {
            log.debug("Ingestion disabled (novelrealm.ingestion.enabled=false): run skipped.");

            return;
        }

        try {
            job.launchFullSync();
        } catch (TaskRejectedException exception) {
            log.warn("Scheduled ingestion run skipped: the queue of the ingestion thread is full.");
        }
    }
}
