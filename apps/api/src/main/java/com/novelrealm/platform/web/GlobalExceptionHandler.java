package com.novelrealm.platform.web;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.novelrealm.platform.web.SafeTextValidator.UnsafeJsonTextException;
import com.novelrealm.platform.web.SafeTextValidator.UnsafeParameterException;

/**
 * The errors that belong to no module: an invalid request body, a text with a character the database cannot keep, and
 * a multipart request over the transport limit.
 *
 * <p>A handler that rethrows the exception it received leaves it to the default handling of Spring, as if it had no
 * handler.
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    static final String VALIDATION_FAILED = "Validation échouée";
    static final String FILE_TOO_LARGE = "Fichier trop volumineux";

    /** The SQLState of PostgreSQL for a byte its encoding refuses, the NUL among them. */
    private static final String UNTRANSLATABLE_CHARACTER = "22021";

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ValidationErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new HashMap<>();

        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }

        return invalid(errors);
    }

    /** A JSON string refused by {@link SafeTextValidator}; any other unreadable body keeps the answer of Spring. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ValidationErrorResponse> handleUnreadable(HttpMessageNotReadableException exception) {
        if (!(exception.getMostSpecificCause() instanceof UnsafeJsonTextException unsafe)) {
            throw exception;
        }

        return invalid(Map.of(unsafe.field(), SafeTextValidator.UNSAFE_CHARACTER));
    }

    @ExceptionHandler(UnsafeParameterException.class)
    ResponseEntity<ErrorResponse> handleUnsafeParameter(UnsafeParameterException exception) {
        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, SafeTextValidator.UNSAFE_CHARACTER);
    }

    @ExceptionHandler(SelectionConflictException.class)
    ResponseEntity<SelectionConflictException.SelectionConflictResponse> handleSelectionConflict(
            SelectionConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(exception.response());
    }

    /**
     * The last net under {@link SafeTextValidator}: a text that reached PostgreSQL with a character it refuses is the
     * request's fault, not the server's. Any other violation keeps the answer of Spring.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException exception) {
        SQLException refusal = sqlCause(exception)
                .filter(sql -> UNTRANSLATABLE_CHARACTER.equals(sql.getSQLState()))
                .orElseThrow(() -> exception);

        log.warn("Text refused by the database (SQLState {}): {}", refusal.getSQLState(), refusal.getMessage());

        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, SafeTextValidator.UNSAFE_CHARACTER);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException exception) {
        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, FILE_TOO_LARGE);
    }

    private static Optional<SQLException> sqlCause(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                return Optional.of(sql);
            }
        }

        return Optional.empty();
    }

    private static ResponseEntity<ValidationErrorResponse> invalid(Map<String, String> errors) {
        HttpStatus status = HttpStatus.BAD_REQUEST;

        return ResponseEntity.status(status)
                .body(new ValidationErrorResponse(status.value(), VALIDATION_FAILED, errors));
    }
}
