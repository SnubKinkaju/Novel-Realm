package com.novelrealm.module.review;

import java.util.List;
import org.springframework.http.HttpStatus;
import com.novelrealm.platform.web.ErrorKind;

public enum ReviewErrorKind implements ErrorKind {
    REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND), REVIEW_TOO_LONG(HttpStatus.BAD_REQUEST), RATING_OUT_OF_RANGE(HttpStatus.BAD_REQUEST);
    private final HttpStatus status;
    ReviewErrorKind(HttpStatus status) { this.status = status; }
    @Override public HttpStatus status() { return status; }
    @Override public List<String> args() {
        return switch (this) {
            case REVIEW_TOO_LONG -> List.of("max");
            case RATING_OUT_OF_RANGE -> List.of("min", "max");
            default -> List.of();
        };
    }
}
