package com.novelrealm.module.discussion.message;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.novelrealm.platform.web.ErrorResponse;

@RestControllerAdvice
class DiscussionExceptionHandler {

    @ExceptionHandler(CommentRateLimitedException.class)
    ResponseEntity<ErrorResponse> handleCommentRateLimited(CommentRateLimitedException exception) {
        return ErrorResponse.respond(HttpStatus.TOO_MANY_REQUESTS, exception.getMessage());
    }

    @ExceptionHandler(InvalidMentionException.class)
    ResponseEntity<ErrorResponse> handleInvalidMention(InvalidMentionException exception) {
        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(InvalidCommentException.class)
    ResponseEntity<ErrorResponse> handleInvalidComment(InvalidCommentException exception) {
        return ErrorResponse.respond(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
