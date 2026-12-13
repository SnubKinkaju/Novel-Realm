package com.novelrealm.module.account.profile;

/**
 * The current password given to change it is wrong. The reader is signed in, so the API answers 403 and not 401,
 * which clients read as an expired session.
 */
class WrongCurrentPasswordException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    WrongCurrentPasswordException() {
        super(com.novelrealm.module.account.failure.AccountErrorKind.WRONG_CURRENT_PASSWORD);
    }
}
