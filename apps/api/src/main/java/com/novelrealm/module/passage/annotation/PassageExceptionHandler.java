package com.novelrealm.module.passage.annotation;

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class PassageExceptionHandler {

    @ExceptionHandler(PassageAnnotationNotFoundException.class)
    ResponseEntity<ErrorResponse> handleNotFound(PassageAnnotationNotFoundException exception) {
        return ErrorResponse.respond(HttpStatus.NOT_FOUND, Objects.requireNonNull(exception.getMessage()));
    }

    @ExceptionHandler(InvalidPassageException.class)
    ResponseEntity<ErrorResponse> handleInvalid(InvalidPassageException exception) {
        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, Objects.requireNonNull(exception.getMessage()));
    }
}
