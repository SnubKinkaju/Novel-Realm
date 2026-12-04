package com.novelrealm.module.account.auth;

class EmailAlreadyUsedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    EmailAlreadyUsedException(String email) {
        super("L'email " + email + " est déjà utilisé");
    }
}
