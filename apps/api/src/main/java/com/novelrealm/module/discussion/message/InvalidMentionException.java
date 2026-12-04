package com.novelrealm.module.discussion.message;

/**
 * Mentions a message cannot carry, such as too many of them. An unknown user id is not an error: the account may have
 * been deleted between the autocompletion and the post. Answers 400.
 */
public class InvalidMentionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidMentionException(String message) {
        super(message);
    }
}
