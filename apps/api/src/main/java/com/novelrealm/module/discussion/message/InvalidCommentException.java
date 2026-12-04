package com.novelrealm.module.discussion.message;

/** A message that breaks a rule of the discussion: empty, a GIF from elsewhere, a wrong emoji or vote. Answers 400. */
public class InvalidCommentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidCommentException(String message) {
        super(message);
    }
}
