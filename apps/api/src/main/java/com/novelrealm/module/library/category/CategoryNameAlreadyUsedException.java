package com.novelrealm.module.library.category;

class CategoryNameAlreadyUsedException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    CategoryNameAlreadyUsedException(String name) {
        super(com.novelrealm.module.library.failure.LibraryErrorKind.SHELF_NAME_TAKEN, java.util.Map.of("name", name));
    }
}
