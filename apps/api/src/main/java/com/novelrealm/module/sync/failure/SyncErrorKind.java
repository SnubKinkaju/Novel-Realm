package com.novelrealm.module.sync.failure;

import java.util.List;

import org.springframework.http.HttpStatus;

import com.novelrealm.platform.web.ErrorKind;

public enum SyncErrorKind implements ErrorKind {
    SYNC_ACCOUNT_MISMATCH(HttpStatus.CONFLICT),
    SYNC_BATCH_TOO_LARGE(HttpStatus.BAD_REQUEST),
    SYNC_COVER_HASH_MISMATCH(HttpStatus.BAD_REQUEST),
    SYNC_COVER_NOT_FOUND(HttpStatus.NOT_FOUND),
    SYNC_COVER_QUOTA_REACHED(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    SyncErrorKind(HttpStatus status) {
        this.status = status;
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public List<String> args() {
        return switch (this) {
            case SYNC_BATCH_TOO_LARGE -> List.of("max");
            case SYNC_ACCOUNT_MISMATCH, SYNC_COVER_HASH_MISMATCH, SYNC_COVER_NOT_FOUND, SYNC_COVER_QUOTA_REACHED ->
                    List.of();
        };
    }
}
