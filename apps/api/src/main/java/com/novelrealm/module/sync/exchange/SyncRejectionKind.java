package com.novelrealm.module.sync.exchange;

import java.util.List;

import org.springframework.http.HttpStatus;

import com.novelrealm.platform.web.ErrorKind;

/**
 * Why the server refused one entry of a batch. The batch answers 200 whatever it refused: {@link #status()} is that of
 * the same refusal as an error of its own.
 */
public enum SyncRejectionKind implements ErrorKind {
    SYNC_SOURCE_INVALID,
    SYNC_ADDRESS_INVALID,
    SYNC_NOTES_TOO_LONG,
    SYNC_PREFERENCE_INVALID,
    SYNC_QUOTA_REACHED;

    @Override
    public HttpStatus status() {
        return HttpStatus.UNPROCESSABLE_CONTENT;
    }

    @Override
    public List<String> args() {
        return List.of();
    }
}
