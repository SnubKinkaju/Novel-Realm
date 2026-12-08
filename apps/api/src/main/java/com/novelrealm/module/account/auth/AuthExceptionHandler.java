package com.novelrealm.module.account.auth;

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class AuthExceptionHandler {

    @ExceptionHandler(EmailAlreadyUsedException.class)
    ResponseEntity<ErrorResponse> handleEmailAlreadyUsed(EmailAlreadyUsedException exception) {
        return ErrorResponse.respond(HttpStatus.CONFLICT, Objects.requireNonNull(exception.getMessage()));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ErrorResponse> handleInvalidCredentials(InvalidCredentialsException exception) {
        return ErrorResponse.respond(HttpStatus.UNAUTHORIZED, Objects.requireNonNull(exception.getMessage()));
    }
}
