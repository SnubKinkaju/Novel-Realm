package com.novelrealm.module.ingestion.source;

/**
 * The source cannot be reached, or answers with an error, once the retries are spent. The ingestion catches it for each
 * novel and each chapter, so that an outage of the source never stops the application: the next run tries again.
 */
public class SourceUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SourceUnavailableException(String message) {
        super(message);
    }

    public SourceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
