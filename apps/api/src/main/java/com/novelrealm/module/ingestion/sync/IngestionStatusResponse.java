package com.novelrealm.module.ingestion.sync;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * The ingestion now, for the admin page: the import running and the imports waiting. It keeps no history.
 *
 * @param active the import running, null when none is
 */
public record IngestionStatusResponse(@Nullable ActiveImport active, List<QueuedImport> queue) {

    /**
     * The import running: its novel, its phase and its chapters.
     *
     * @param title   the slug until the detail of the novel arrives
     * @param phase   {@code fetching-detail}, {@code listing-chapters}, {@code downloading} or {@code finishing}
     * @param done    the chapters of the novel stored so far
     * @param total   the chapters the source announces, 0 while unknown
     * @param skipped the chapters left out: locked, empty or with a decimal number
     */
    public record ActiveImport(
            String slug, String title, String phase,
            int done, int total, int skipped, Instant startedAt) {
    }

    public record QueuedImport(String slug, Instant queuedAt) {
    }
}
