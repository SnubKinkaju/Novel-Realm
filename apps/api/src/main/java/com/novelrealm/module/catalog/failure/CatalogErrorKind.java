package com.novelrealm.module.catalog.failure;

import java.util.List;
import org.springframework.http.HttpStatus;
import com.novelrealm.platform.web.ErrorKind;

public enum CatalogErrorKind implements ErrorKind {
    NOVEL_NOT_FOUND(HttpStatus.NOT_FOUND), CHAPTER_NOT_FOUND(HttpStatus.NOT_FOUND), GENRE_IDS_REQUIRED(HttpStatus.BAD_REQUEST);
    private final HttpStatus status;
    CatalogErrorKind(HttpStatus status) { this.status = status; }
    @Override public HttpStatus status() { return status; }
    @Override public List<String> args() { return List.of(); }
}
