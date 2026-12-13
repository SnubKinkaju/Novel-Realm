package com.novelrealm.module.account.auth;

import com.novelrealm.module.account.failure.AccountErrorKind;

class EmailAlreadyUsedException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    EmailAlreadyUsedException(String email) {
        super(com.novelrealm.module.account.failure.AccountErrorKind.EMAIL_TAKEN);
    }
}
