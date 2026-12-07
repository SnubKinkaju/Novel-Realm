package com.novelrealm.platform.web;

import java.time.Instant;
import java.util.Objects;

import org.springframework.http.HttpStatus;

public class SelectionConflictException extends RuntimeException {
    public record SelectionConflictResponse(int status, String message, Instant timestamp, String code) {}

    private final String code;

    public SelectionConflictException(String code, String message) {
        super(message);
        this.code = code;
    }

    public static SelectionConflictException stale() {
        return new SelectionConflictException("STALE_SELECTION", "La sélection a changé. Actualisez-la.");
    }

    SelectionConflictResponse response() {
        return new SelectionConflictResponse(HttpStatus.CONFLICT.value(), Objects.requireNonNull(getMessage()),
                Instant.now(), code);
    }
}
