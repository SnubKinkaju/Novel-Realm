package com.novelrealm.module.library.entry;

import com.novelrealm.module.library.failure.LibraryErrorKind;

class LibraryEntryNotFoundException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    LibraryEntryNotFoundException(Long novelId) {
        super(com.novelrealm.module.library.failure.LibraryErrorKind.LIBRARY_ENTRY_NOT_FOUND);
    }
}
