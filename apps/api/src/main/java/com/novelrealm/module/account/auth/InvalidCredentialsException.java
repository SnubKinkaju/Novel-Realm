package com.novelrealm.module.account.auth;

import com.novelrealm.module.account.failure.AccountErrorKind;

public class InvalidCredentialsException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    public InvalidCredentialsException() {
        super(com.novelrealm.module.account.failure.AccountErrorKind.INVALID_CREDENTIALS);
    }
}
