package com.novelrealm.module.catalog.browsing;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.module.catalog.chapter.ChapterNotFoundException;
import com.novelrealm.module.catalog.novel.NovelNotFoundException;
import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class CatalogExceptionHandler {

    @ExceptionHandler({NovelNotFoundException.class, ChapterNotFoundException.class})
    ResponseEntity<ErrorResponse> handleNotFound(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(HttpStatus.NOT_FOUND.value(), ex.getMessage()));
    }
}
