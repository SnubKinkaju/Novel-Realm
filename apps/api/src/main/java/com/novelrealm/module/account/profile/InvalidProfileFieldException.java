package com.novelrealm.module.account.profile;

/**
 * A profile field is invalid once cleaned: a pseudo out of bounds, preferences that are not a JSON object or too large.
 */
class InvalidProfileFieldException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    InvalidProfileFieldException(com.novelrealm.platform.web.ErrorKind code) {
        super(code);
    }

    InvalidProfileFieldException(com.novelrealm.platform.web.ErrorKind code, java.util.Map<String, ?> args) {
        super(code, args);
    }
}
