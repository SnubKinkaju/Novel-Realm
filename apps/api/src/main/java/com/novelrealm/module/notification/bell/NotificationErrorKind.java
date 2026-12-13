package com.novelrealm.module.notification.bell;

import java.util.List;

import org.springframework.http.HttpStatus;

import com.novelrealm.platform.web.ErrorKind;

public enum NotificationErrorKind implements ErrorKind {
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND),
    INVALID_NOTIFICATION_ID(HttpStatus.BAD_REQUEST),
    PUSH_TOKEN_REQUIRED(HttpStatus.BAD_REQUEST),
    PUSH_TOKEN_TOO_LONG(HttpStatus.BAD_REQUEST),
    APP_VERSION_TOO_LONG(HttpStatus.BAD_REQUEST),
    NOTIFICATION_UNAVAILABLE(HttpStatus.NOT_FOUND);

    private final HttpStatus status;

    NotificationErrorKind(HttpStatus status) {
        this.status = status;
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public List<String> args() {
        return List.of();
    }
}
