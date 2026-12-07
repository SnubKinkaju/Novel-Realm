package com.novelrealm.platform.web;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** The body of every error the API answers: its status, a message for the reader, and when it happened. */
public record ErrorResponse(int status, String message, Instant timestamp) {

    public ErrorResponse(int status, String message) {
        this(status, message, Instant.now());
    }

    /**
     * The response of an exception handler: this status, and a body that repeats it with the message. An exception
     * thrown without a message answers the reason phrase of its status.
     */
    public static ResponseEntity<ErrorResponse> respond(HttpStatus status, @Nullable String message) {
        String said = Objects.requireNonNullElse(message, status.getReasonPhrase());

        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), said));
    }
}
