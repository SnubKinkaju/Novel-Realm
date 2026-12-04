package com.novelrealm.module.library.category;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class CategoryExceptionHandler {

    @ExceptionHandler(CategoryNotFoundException.class)
    ResponseEntity<ErrorResponse> handleCategoryNotFound(CategoryNotFoundException exception) {
        return ErrorResponse.respond(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(CategoryNameAlreadyUsedException.class)
    ResponseEntity<ErrorResponse> handleCategoryNameAlreadyUsed(CategoryNameAlreadyUsedException exception) {
        return ErrorResponse.respond(HttpStatus.CONFLICT, exception.getMessage());
    }
}
