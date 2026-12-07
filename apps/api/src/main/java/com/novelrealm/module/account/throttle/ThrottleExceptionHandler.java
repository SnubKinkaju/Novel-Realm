package com.novelrealm.module.account.throttle;

import java.util.Objects;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class ThrottleExceptionHandler {

    @ExceptionHandler(TooManyAttemptsException.class)
    ResponseEntity<ErrorResponse> handleTooManyAttempts(TooManyAttemptsException exception) {
        HttpStatus status = HttpStatus.TOO_MANY_REQUESTS;

        return ResponseEntity.status(status)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(exception.retryAfter().toSeconds()))
                .body(new ErrorResponse(status.value(), Objects.requireNonNull(exception.getMessage())));
    }
}
