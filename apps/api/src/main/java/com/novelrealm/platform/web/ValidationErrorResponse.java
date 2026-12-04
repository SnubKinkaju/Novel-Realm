package com.novelrealm.platform.web;

import java.time.Instant;
import java.util.Map;

/** The body of a request that failed its validation: the message of each invalid field, by field name. */
public record ValidationErrorResponse(int status, String message, Map<String, String> errors, Instant timestamp) {

    public ValidationErrorResponse(int status, String message, Map<String, String> errors) {
        this(status, message, errors, Instant.now());
    }
}
