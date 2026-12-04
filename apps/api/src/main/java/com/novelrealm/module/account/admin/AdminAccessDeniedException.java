package com.novelrealm.module.account.admin;

/** The caller is signed in but is not on the administrator allow-list ({@code app.admin-emails}). */
public class AdminAccessDeniedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AdminAccessDeniedException() {
        super("Accès réservé à l'administration.");
    }
}
