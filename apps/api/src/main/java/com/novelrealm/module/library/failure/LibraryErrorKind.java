package com.novelrealm.module.library.failure;

import java.util.List;
import org.springframework.http.HttpStatus;
import com.novelrealm.platform.web.ErrorKind;

public enum LibraryErrorKind implements ErrorKind {
    SHELF_NOT_FOUND(HttpStatus.NOT_FOUND), SHELF_NAME_TAKEN(HttpStatus.CONFLICT), SHELF_NAME_REQUIRED(HttpStatus.BAD_REQUEST),
    SHELF_NAME_TOO_LONG(HttpStatus.BAD_REQUEST), SHELF_OR_NOVEL_NOT_FOUND(HttpStatus.NOT_FOUND),
    LIBRARY_ENTRY_EXISTS(HttpStatus.CONFLICT), LIBRARY_ENTRY_NOT_FOUND(HttpStatus.NOT_FOUND), STATUS_REQUIRED(HttpStatus.BAD_REQUEST),
    CHAPTER_MAP_MISMATCH(HttpStatus.UNPROCESSABLE_CONTENT);
    private final HttpStatus status;
    LibraryErrorKind(HttpStatus status) { this.status = status; }
    @Override public HttpStatus status() { return status; }
    @Override public List<String> args() {
        return switch (this) {
            case SHELF_NAME_TAKEN -> List.of("name");
            case SHELF_NAME_TOO_LONG -> List.of("max");
            default -> List.of();
        };
    }
}
