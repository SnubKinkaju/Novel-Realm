package com.novelrealm.module.ingestion.job;

import java.util.List;

import org.springframework.http.HttpStatus;

import com.novelrealm.platform.web.ErrorKind;

enum IngestionErrorKind implements ErrorKind {
    IMPORT_QUEUE_FULL(HttpStatus.SERVICE_UNAVAILABLE),
    FULL_SYNC_STARTED(HttpStatus.ACCEPTED),
    IMPORT_QUEUED(HttpStatus.ACCEPTED);

    private final HttpStatus status;

    IngestionErrorKind(HttpStatus status) {
        this.status = status;
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public List<String> args() {
        return this == IMPORT_QUEUED ? List.of("slug") : List.of();
    }
}
