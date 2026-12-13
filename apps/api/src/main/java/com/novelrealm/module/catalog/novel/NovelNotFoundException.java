package com.novelrealm.module.catalog.novel;

import com.novelrealm.module.catalog.failure.CatalogErrorKind;

public class NovelNotFoundException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    public NovelNotFoundException(Long id) {
        super(com.novelrealm.module.catalog.failure.CatalogErrorKind.NOVEL_NOT_FOUND);
    }
}
