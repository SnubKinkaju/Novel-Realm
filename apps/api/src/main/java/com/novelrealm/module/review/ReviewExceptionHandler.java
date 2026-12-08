package com.novelrealm.module.review;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class ReviewExceptionHandler {

    @ExceptionHandler(ReviewNotFoundException.class)
    ResponseEntity<ErrorResponse> handleReviewNotFound(ReviewNotFoundException exception) {
        return ErrorResponse.respond(HttpStatus.NOT_FOUND, exception.getMessage());
    }
}
