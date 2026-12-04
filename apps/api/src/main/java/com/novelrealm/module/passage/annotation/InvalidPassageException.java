package com.novelrealm.module.passage.annotation;

/**
 * A passage annotation names nothing usable: a block outside the chapter, an empty or too long message or selection,
 * no emoji. Answers 400.
 */
public class InvalidPassageException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidPassageException(String message) {
        super(message);
    }
}
