package com.novelrealm.module.catalog.edition;

import com.novelrealm.module.catalog.failure.CatalogErrorKind;
import com.novelrealm.platform.web.ApiException;

public class EditionNotFoundException extends ApiException {

    private static final long serialVersionUID = 1L;

    public EditionNotFoundException() {
        super(CatalogErrorKind.EDITION_NOT_FOUND);
    }
}
