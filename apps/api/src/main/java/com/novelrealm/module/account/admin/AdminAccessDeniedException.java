package com.novelrealm.module.account.admin;

import com.novelrealm.module.account.failure.AccountErrorKind;

/** The caller is signed in but is not on the administrator allow-list ({@code app.admin-emails}). */
public class AdminAccessDeniedException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    public AdminAccessDeniedException() {
        super(com.novelrealm.module.account.failure.AccountErrorKind.ADMIN_ONLY);
    }
}
