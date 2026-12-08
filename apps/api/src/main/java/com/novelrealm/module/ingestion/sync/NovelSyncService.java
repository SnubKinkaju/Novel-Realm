package com.novelrealm.module.ingestion.sync;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.novelrealm.module.ingestion.sync.NovelDiscoveryService.DiscoverResult;
import com.novelrealm.module.ingestion.sync.NovelMaintenanceService.MaintenanceResult;

/**
 * The runs of the ingestion, one at a time under the ingestion lock: the import of one novel, or a full run, discovery
 * of new novels first, then maintenance of the stored ones. The goal of the full runs is a complete mirror of the
 * source, reached run after run, then kept. No error leaves a run: the next one tries again. See
 * docs/features/ingestion.md.
 */
@Service
public class NovelSyncService {

    private static final Logger log = LoggerFactory.getLogger(NovelSyncService.class);

    record RunSummary(DiscoverResult discovery, MaintenanceResult maintenance) {
    }

    private final NovelDiscoveryService discoverer;
    private final NovelMaintenanceService maintainer;
    private final NovelImportService importer;
    private final IngestionLockService ingestionLock;

    NovelSyncService(NovelDiscoveryService discoverer, NovelMaintenanceService maintainer,
            NovelImportService importer, IngestionLockService ingestionLock) {
        this.discoverer = discoverer;
        this.maintainer = maintainer;
        this.importer = importer;
        this.ingestionLock = ingestionLock;
    }

    /**
     * Imports or completes a novel.
     *
     * @return false when the import was skipped, the lock being held by another run or out of reach
     */
    public boolean importExclusively(String slug) {
        return ingestionLock.runIfFree(() -> importReportingErrors(slug));
    }

    /** A full run, skipped when another run holds the lock. */
    public void runExclusively() {
        ingestionLock.runIfFree(() -> {
            try {
                runFullSync();
            } catch (RuntimeException ex) {
                log.error("Ingestion run interrupted by an error: {}", ex.getMessage(), ex);
            }
        });
    }

    RunSummary runFullSync() {
        log.info("Ingestion: full run starts.");
        DiscoverResult discovery = discoverer.discoverNew();
        MaintenanceResult maintenance = maintainer.syncExisting();
        log.info("Ingestion: run done, discovery(added={}, failed={}), "
                + "maintenance(updated={}, unchanged={}, +chapters={}, failed={}).",
                discovery.added(), discovery.failed(),
                maintenance.novelsUpdated(), maintenance.novelsUnchanged(),
                maintenance.importedChapters(), maintenance.failed());
        return new RunSummary(discovery, maintenance);
    }

    private void importReportingErrors(String slug) {
        try {
            importer.importNovel(slug);
        } catch (RuntimeException ex) {
            log.error("Background import of '{}' failed: {}", slug, ex.getMessage(), ex);
        }
    }
}
