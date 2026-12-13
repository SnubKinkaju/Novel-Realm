package com.novelrealm.module.account.user;

import com.novelrealm.module.account.failure.AccountErrorKind;

public class UserNotFoundException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    public UserNotFoundException(Long id) {
        super(com.novelrealm.module.account.failure.AccountErrorKind.USER_NOT_FOUND);
    }

    public UserNotFoundException(String email) {
        super(com.novelrealm.module.account.failure.AccountErrorKind.USER_NOT_FOUND);
    }
}
