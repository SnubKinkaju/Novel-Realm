package com.novelrealm.module.discussion.comment;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class CommentExceptionHandler {

    @ExceptionHandler(ChapterCommentNotFoundException.class)
    ResponseEntity<ErrorResponse> handleChapterCommentNotFound(ChapterCommentNotFoundException exception) {
        return ErrorResponse.respond(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(CommentNotOwnedException.class)
    ResponseEntity<ErrorResponse> handleCommentNotOwned(CommentNotOwnedException exception) {
        return ErrorResponse.respond(HttpStatus.FORBIDDEN, exception.getMessage());
    }
}
