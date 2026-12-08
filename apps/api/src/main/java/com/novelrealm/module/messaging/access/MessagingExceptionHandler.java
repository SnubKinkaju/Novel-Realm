package com.novelrealm.module.messaging.access;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice(basePackages = "com.novelrealm.module.messaging")
class MessagingExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorResponse> problem(ResponseStatusException failure) {
        HttpStatus status = HttpStatus.valueOf(failure.getStatusCode().value());

        return ErrorResponse.respond(status, failure.getReason() == null ? status.getReasonPhrase() : failure.getReason());
    }
}
