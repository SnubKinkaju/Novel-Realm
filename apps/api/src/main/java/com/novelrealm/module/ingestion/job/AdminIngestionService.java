package com.novelrealm.module.ingestion.job;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;

import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.sync.IngestionProgressService;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse;

/** What an administrator asks of the ingestion: an import, a full run, and the state of both. */
@Service
class AdminIngestionService {

    private static final String FULL_SYNC_TARGET = "full-sync";
    private static final String QUEUE_FULL = "Trop d'imports en attente. Réessaie quand la file se sera vidée.";
    private static final String FULL_SYNC_STARTED =
            "Cycle de synchronisation lancé en arrière-plan (ignoré si un autre est déjà en cours).";

    private final IngestionJob job;
    private final IngestionProgressService progress;
    private final SourcePort source;

    AdminIngestionService(IngestionJob job, IngestionProgressService progress, SourcePort source) {
        this.job = job;
        this.progress = progress;
        this.source = source;
    }

    /**
     * Queues the import of a novel. It shows in the queue before it is launched, so that it is visible while the
     * ingestion thread is busy with another.
     *
     * @return not accepted when the queue of the ingestion thread is full
     */
    IngestionJobResponse queueImport(String slug) {
        progress.enqueue(slug);

        try {
            job.launchImport(slug);
        } catch (TaskRejectedException ex) {
            progress.dequeue(slug);

            return new IngestionJobResponse(false, source.sourceKey(), slug, QUEUE_FULL);
        }

        return new IngestionJobResponse(true, source.sourceKey(), slug,
                "Import de « " + slug + " » ajouté à la file. Suis la progression ci-dessous.");
    }

    /**
     * Queues the sync of the whole catalogue of the source.
     *
     * @return not accepted when the queue of the ingestion thread is full
     */
    IngestionJobResponse startFullSync() {
        try {
            job.launchFullSync();
        } catch (TaskRejectedException ex) {
            return new IngestionJobResponse(false, source.sourceKey(), FULL_SYNC_TARGET, QUEUE_FULL);
        }

        return new IngestionJobResponse(true, source.sourceKey(), FULL_SYNC_TARGET, FULL_SYNC_STARTED);
    }

    IngestionStatusResponse status() {
        return progress.snapshot();
    }
}
