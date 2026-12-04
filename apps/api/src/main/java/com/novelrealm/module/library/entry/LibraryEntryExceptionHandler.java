package com.novelrealm.module.library.entry;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class LibraryEntryExceptionHandler {

    @ExceptionHandler(LibraryEntryNotFoundException.class)
    ResponseEntity<ErrorResponse> handleLibraryEntryNotFound(LibraryEntryNotFoundException exception) {
        return ErrorResponse.respond(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(LibraryEntryAlreadyExistsException.class)
    ResponseEntity<ErrorResponse> handleLibraryEntryAlreadyExists(LibraryEntryAlreadyExistsException exception) {
        return ErrorResponse.respond(HttpStatus.CONFLICT, exception.getMessage());
    }
}
