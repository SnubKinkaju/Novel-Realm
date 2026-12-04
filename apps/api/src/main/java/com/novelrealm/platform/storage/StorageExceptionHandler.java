package com.novelrealm.platform.storage;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class StorageExceptionHandler {

    @ExceptionHandler(InvalidUploadException.class)
    ResponseEntity<ErrorResponse> handleInvalidUpload(InvalidUploadException exception) {
        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
