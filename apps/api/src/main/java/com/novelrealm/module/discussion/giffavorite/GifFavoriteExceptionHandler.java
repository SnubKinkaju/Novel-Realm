package com.novelrealm.module.discussion.giffavorite;

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class GifFavoriteExceptionHandler {

    @ExceptionHandler(GifFavoriteLimitException.class)
    ResponseEntity<ErrorResponse> handleGifFavoriteLimit(GifFavoriteLimitException exception) {
        return ErrorResponse.respond(HttpStatus.CONFLICT, Objects.requireNonNull(exception.getMessage()));
    }
}
