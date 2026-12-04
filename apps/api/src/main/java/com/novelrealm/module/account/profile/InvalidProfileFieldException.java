package com.novelrealm.module.account.profile;

/**
 * A profile field is invalid once cleaned: a pseudo out of bounds, preferences that are not a JSON object or too large.
 */
class InvalidProfileFieldException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    InvalidProfileFieldException(String message) {
        super(message);
    }
}
