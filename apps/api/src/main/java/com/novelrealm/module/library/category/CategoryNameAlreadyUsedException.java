package com.novelrealm.module.library.category;

class CategoryNameAlreadyUsedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    CategoryNameAlreadyUsedException(String name) {
        super("Vous avez déjà une étagère nommée « " + name + " »");
    }
}
