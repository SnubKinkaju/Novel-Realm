package com.novelrealm.module.account.profile;

/** A Google account has no local password to change. */
class PasswordChangeNotAllowedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    PasswordChangeNotAllowedException() {
        super("Ce compte utilise la connexion Google : le mot de passe se gère chez Google");
    }
}
