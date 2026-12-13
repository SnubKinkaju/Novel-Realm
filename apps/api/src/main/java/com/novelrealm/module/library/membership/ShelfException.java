package com.novelrealm.module.library.membership;

import com.novelrealm.platform.web.ApiException;
import com.novelrealm.platform.web.ErrorKind.Platform;
import com.novelrealm.module.library.failure.LibraryErrorKind;

public class ShelfException extends ApiException {

    private ShelfException(com.novelrealm.platform.web.ErrorKind code) {
        super(code);
    }

    public static ApiException invalid() {
        return new ApiException(Platform.INVALID_SELECTION);
    }

    public static ShelfException missing() {
        return new ShelfException(LibraryErrorKind.SHELF_OR_NOVEL_NOT_FOUND);
    }

    public static ApiException choose() {
        return new ApiException(Platform.CATEGORY_SELECTION_REQUIRED);
    }
}
