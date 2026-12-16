package com.novelrealm.module.sync.device;

import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.sync.cover.SyncCoverService;

/**
 * Forgets the batches older than {@link #KEPT_FOR} each night, and the cover images no novel of their member names a
 * day after their upload. The member rows themselves, the removals included, are never purged: a device that starts
 * over must find them to keep what it removed removed.
 */
@Component
class SyncBatchPurgeJob {

    static final Duration KEPT_FOR = Duration.ofDays(14);

    private static final Logger log = LoggerFactory.getLogger(SyncBatchPurgeJob.class);

    private final SyncDeviceRepository devices;
    private final SyncCoverService covers;

    SyncBatchPurgeJob(SyncDeviceRepository devices, SyncCoverService covers) {
        this.devices = devices;
        this.covers = covers;
    }

    @Scheduled(cron = "0 40 3 * * *")
    @Transactional
    public void purge() {
        int batches = devices.purgeBatchesBefore(Instant.now().minus(KEPT_FOR));
        int images = covers.purgeUnnamed();

        log.info("Sync purge: {} batches and {} cover images forgotten.", batches, images);
    }
}
