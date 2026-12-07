package com.novelrealm.module.passage.quote;

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class QuoteExceptionHandler {

    @ExceptionHandler(QuoteNotFoundException.class)
    ResponseEntity<ErrorResponse> handleNotFound(QuoteNotFoundException exception) {
        return ErrorResponse.respond(HttpStatus.NOT_FOUND, Objects.requireNonNull(exception.getMessage()));
    }
}
