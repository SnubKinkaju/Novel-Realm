package com.novelrealm.module.library.migration;

import com.novelrealm.module.library.failure.LibraryErrorKind;
import com.novelrealm.platform.web.ApiException;

/** A move the server refuses: the novel is not in the member's library, or the chapter map does not fit it. */
class LibraryMoveRefusedException extends ApiException {

    private static final long serialVersionUID = 1L;

    LibraryMoveRefusedException(LibraryErrorKind kind) {
        super(kind);
    }
}
