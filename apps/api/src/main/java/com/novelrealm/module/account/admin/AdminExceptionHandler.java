package com.novelrealm.module.account.admin;

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class AdminExceptionHandler {

    @ExceptionHandler(AdminAccessDeniedException.class)
    ResponseEntity<ErrorResponse> handleAdminAccessDenied(AdminAccessDeniedException exception) {
        return ErrorResponse.respond(HttpStatus.FORBIDDEN, Objects.requireNonNull(exception.getMessage()));
    }
}
