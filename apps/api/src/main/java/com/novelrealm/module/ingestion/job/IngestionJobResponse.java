package com.novelrealm.module.ingestion.job;

/**
 * The answer to a request of ingestion. The work runs in the background, so the answer confirms that it was taken,
 * not its result.
 *
 * @param accepted whether the work was queued
 * @param source   the source concerned, such as {@code chikari}
 * @param target   the slug imported, or {@code full-sync} for a full run
 * @param code     the outcome of the request
 * @param message  a message for the caller
 */
record IngestionJobResponse(boolean accepted, String source, String target, String code, String message) {
}
