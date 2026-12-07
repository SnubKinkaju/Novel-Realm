package com.novelrealm.module.ingestion.sync;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import com.novelrealm.module.ingestion.sync.IngestionStatusResponse.ActiveImport;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse.QueuedImport;

/**
 * The import running and the imports waiting, in memory: the ingestion thread writes them, a web thread reads them.
 * They do not survive a restart, and neither does a background import.
 */
@Service
public class IngestionProgressService {

    private static final int UNKNOWN_TOTAL = 0;

    private final AtomicReference<@Nullable ActiveImport> active = new AtomicReference<>();
    private final ConcurrentLinkedQueue<QueuedImport> queue = new ConcurrentLinkedQueue<>();

    public void enqueue(String slug) {
        queue.add(new QueuedImport(slug, Instant.now()));
    }

    public void dequeue(String slug) {
        queue.removeIf(queued -> queued.slug().equals(slug));
    }

    public IngestionStatusResponse snapshot() {
        return new IngestionStatusResponse(active.get(), List.copyOf(queue));
    }

    /** An import starts: it leaves the queue, titled by its slug until the detail of the novel arrives. */
    void start(String slug) {
        dequeue(slug);
        active.set(new ActiveImport(slug, slug, ImportStatus.FETCHING_DETAIL.label(), 0, UNKNOWN_TOTAL, 0,
                Instant.now()));
    }

    void enter(ImportStatus status, String title, int total) {
        active.updateAndGet(current -> current == null ? null
                : new ActiveImport(current.slug(), title, status.label(), current.done(), total, current.skipped(),
                        current.startedAt()));
    }

    /** Adds to the chapters done and skipped, leaving the phase as it is. */
    void progress(int doneDelta, int skippedDelta) {
        active.updateAndGet(current -> current == null ? null
                : new ActiveImport(current.slug(), current.title(), current.phase(), current.done() + doneDelta,
                        current.total(), current.skipped() + skippedDelta, current.startedAt()));
    }

    /** The import of this slug ended, whether it succeeded or not. */
    void finish(String slug) {
        active.updateAndGet(current -> current != null && current.slug().equals(slug) ? null : current);
    }
}
