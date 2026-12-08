package com.novelrealm.module.passage.quotecard;

import java.util.Objects;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class QuoteCardExceptionHandler {

    @ExceptionHandler(QuoteCardException.class)
    ResponseEntity<ErrorResponse> handle(QuoteCardException exception) {
        return ErrorResponse.respond(exception.status(), Objects.requireNonNull(exception.getMessage()));
    }
}
