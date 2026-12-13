package com.novelrealm.module.library.category;

/**
 * The category does not exist or belongs to another reader: both answer the same, so that nobody learns which
 * categories other readers have.
 */
class CategoryNotFoundException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    CategoryNotFoundException(Long id) {
        super(com.novelrealm.module.library.failure.LibraryErrorKind.SHELF_NOT_FOUND);
    }
}
