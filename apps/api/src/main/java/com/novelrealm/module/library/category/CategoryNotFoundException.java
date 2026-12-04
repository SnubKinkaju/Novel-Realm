package com.novelrealm.module.library.category;

/**
 * The category does not exist or belongs to another reader: both answer the same, so that nobody learns which
 * categories other readers have.
 */
class CategoryNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    CategoryNotFoundException(Long id) {
        super("Aucune étagère trouvée avec l'id " + id);
    }
}
