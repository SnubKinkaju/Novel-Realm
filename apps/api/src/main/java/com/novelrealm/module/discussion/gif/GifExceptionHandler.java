package com.novelrealm.module.discussion.gif;

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class GifExceptionHandler {

    @ExceptionHandler(GifUnavailableException.class)
    ResponseEntity<ErrorResponse> handleGifUnavailable(GifUnavailableException exception) {
        return ErrorResponse.respond(HttpStatus.SERVICE_UNAVAILABLE, Objects.requireNonNull(exception.getMessage()));
    }
}
