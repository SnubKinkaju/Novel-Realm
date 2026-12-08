package com.novelrealm.module.library.membership;

import java.time.Instant;
import java.util.Objects;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ShelfExceptionHandler {
    record ShelfErrorResponse(int status, String message, Instant timestamp, String code) {}

    @ExceptionHandler(ShelfException.class)
    ResponseEntity<ShelfErrorResponse> handleShelf(ShelfException exception) {
        String message = Objects.requireNonNull(exception.getMessage());

        return ResponseEntity.status(exception.status).body(new ShelfErrorResponse(
                exception.status.value(), message, Instant.now(), exception.code));
    }
}
