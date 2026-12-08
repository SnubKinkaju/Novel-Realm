package com.novelrealm.module.reading.favorite;

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class ChapterFavoriteExceptionHandler {

    @ExceptionHandler(ChapterFavoriteNotFoundException.class)
    ResponseEntity<ErrorResponse> handleChapterFavoriteNotFound(ChapterFavoriteNotFoundException exception) {
        ErrorResponse error = new ErrorResponse(
                HttpStatus.NOT_FOUND.value(), Objects.requireNonNull(exception.getMessage()));

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }
}
