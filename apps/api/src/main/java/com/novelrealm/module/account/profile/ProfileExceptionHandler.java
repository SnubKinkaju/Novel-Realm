package com.novelrealm.module.account.profile;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class ProfileExceptionHandler {

    @ExceptionHandler(PasswordChangeNotAllowedException.class)
    ResponseEntity<ErrorResponse> handlePasswordChangeNotAllowed(PasswordChangeNotAllowedException exception) {
        return ErrorResponse.respond(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(WrongCurrentPasswordException.class)
    ResponseEntity<ErrorResponse> handleWrongCurrentPassword(WrongCurrentPasswordException exception) {
        return ErrorResponse.respond(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler(InvalidProfileFieldException.class)
    ResponseEntity<ErrorResponse> handleInvalidProfileField(InvalidProfileFieldException exception) {
        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
