package com.novelrealm.module.library.entry;

class LibraryEntryAlreadyExistsException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    LibraryEntryAlreadyExistsException(Long novelId) {
        super("Ce roman (id " + novelId + ") est déjà dans votre bibliothèque");
    }
}
