package com.novelrealm.module.ingestion.job;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.sync.IngestionProgressService;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse;

/** What an administrator asks of the ingestion: an import, a full run, and the state of both. */
@Service
class AdminIngestionService {

    private static final String FULL_SYNC_TARGET = "full-sync";

    private final IngestionJob job;
    private final IngestionProgressService progress;
    private final SourcePort source;
    private final MessageSource messages;

    AdminIngestionService(IngestionJob job, IngestionProgressService progress, SourcePort source, MessageSource messages) {
        this.job = job;
        this.progress = progress;
        this.source = source;
        this.messages = messages;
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

            return response(false, slug, IngestionErrorKind.IMPORT_QUEUE_FULL);
        }

        return response(true, slug, IngestionErrorKind.IMPORT_QUEUED);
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
            return response(false, FULL_SYNC_TARGET, IngestionErrorKind.IMPORT_QUEUE_FULL);
        }

        return response(true, FULL_SYNC_TARGET, IngestionErrorKind.FULL_SYNC_STARTED);
    }

    IngestionStatusResponse status() {
        return progress.snapshot();
    }

    private IngestionJobResponse response(boolean accepted, String target, IngestionErrorKind code) {
        Object[] args = code == IngestionErrorKind.IMPORT_QUEUED ? new Object[] {target} : new Object[0];
        String message = messages.getMessage(code.name(), args, LocaleContextHolder.getLocale());

        return new IngestionJobResponse(accepted, source.sourceKey(), target, code.name(), message);
    }
}
