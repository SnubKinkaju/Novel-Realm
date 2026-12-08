package com.novelrealm.module.social.access;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice(basePackages = {"com.novelrealm.module.social", "com.novelrealm.module.notification.social"})
class SocialExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorResponse> socialError(ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        String reason = exception.getReason();

        return ErrorResponse.respond(status, reason == null ? status.getReasonPhrase() : reason);
    }
}
