package com.novelrealm.module.account.profile;

/** A Google account has no local password to change. */
class PasswordChangeNotAllowedException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    PasswordChangeNotAllowedException() {
        super(com.novelrealm.module.account.failure.AccountErrorKind.PASSWORD_MANAGED_BY_GOOGLE);
    }
}
