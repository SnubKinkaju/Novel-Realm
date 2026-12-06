package com.novelrealm.platform.web;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** The errors that belong to no module: an invalid request body, and a multipart request over the transport limit. */
@RestControllerAdvice
class GlobalExceptionHandler {

    static final String VALIDATION_FAILED = "Validation échouée";
    static final String FILE_TOO_LARGE = "Fichier trop volumineux";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ValidationErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new HashMap<>();

        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }

        HttpStatus status = HttpStatus.BAD_REQUEST;

        return ResponseEntity.status(status).body(new ValidationErrorResponse(status.value(), VALIDATION_FAILED, errors));
    }

    @ExceptionHandler(SelectionConflictException.class)
    ResponseEntity<SelectionConflictException.SelectionConflictResponse> handleSelectionConflict(SelectionConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(exception.response());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException exception) {
        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, FILE_TOO_LARGE);
    }
}
