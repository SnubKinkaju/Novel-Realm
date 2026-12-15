package com.novelrealm.module.catalog.failure;

import java.util.List;
import org.springframework.http.HttpStatus;
import com.novelrealm.platform.web.ErrorKind;

public enum CatalogErrorKind implements ErrorKind {
    NOVEL_NOT_FOUND(HttpStatus.NOT_FOUND), CHAPTER_NOT_FOUND(HttpStatus.NOT_FOUND), GENRE_IDS_REQUIRED(HttpStatus.BAD_REQUEST),
    EDITION_NOT_FOUND(HttpStatus.NOT_FOUND), SOURCE_UNKNOWN(HttpStatus.UNPROCESSABLE_CONTENT),
    ADDRESS_NOT_ON_SOURCE(HttpStatus.UNPROCESSABLE_CONTENT), SOURCE_LANGUAGE_MISMATCH(HttpStatus.UNPROCESSABLE_CONTENT),
    EDITION_FULL(HttpStatus.UNPROCESSABLE_CONTENT), WORK_MERGE_SAME_WORK(HttpStatus.BAD_REQUEST),
    WORK_ABSORBED(HttpStatus.CONFLICT), WORK_MERGE_TWO_SOURCES(HttpStatus.CONFLICT);
    private final HttpStatus status;
    CatalogErrorKind(HttpStatus status) { this.status = status; }
    @Override public HttpStatus status() { return status; }
    @Override public List<String> args() { return List.of(); }
}
