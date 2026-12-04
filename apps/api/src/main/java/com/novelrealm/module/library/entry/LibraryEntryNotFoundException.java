package com.novelrealm.module.library.entry;

class LibraryEntryNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    LibraryEntryNotFoundException(Long novelId) {
        super("Ce roman (id " + novelId + ") n'est pas dans votre bibliothèque");
    }
}
