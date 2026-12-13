package com.novelrealm.module.reading.failure;

import java.util.List;
import org.springframework.http.HttpStatus;
import com.novelrealm.platform.web.ErrorKind;

public enum ReadingErrorKind implements ErrorKind {
    FAVORITE_EXISTS(HttpStatus.CONFLICT), FAVORITE_NOT_FOUND(HttpStatus.NOT_FOUND), DUPLICATE_SELECTION(HttpStatus.BAD_REQUEST),
    FOLLOWED_NOVEL_NOT_FOUND(HttpStatus.NOT_FOUND),
    RESUME_LIMIT_INVALID(HttpStatus.BAD_REQUEST),
    CONFLICTING_CHAPTER_STATES(HttpStatus.BAD_REQUEST), CHAPTER_OUTSIDE_NOVEL(HttpStatus.BAD_REQUEST),
    PERCENT_OUT_OF_RANGE(HttpStatus.BAD_REQUEST);
    private final HttpStatus status;
    ReadingErrorKind(HttpStatus status) { this.status = status; }
    @Override public HttpStatus status() { return status; }
    @Override public List<String> args() { return this == PERCENT_OUT_OF_RANGE ? List.of("min", "max") : List.of(); }
}
