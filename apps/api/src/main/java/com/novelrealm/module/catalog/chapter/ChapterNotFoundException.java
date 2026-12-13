package com.novelrealm.module.catalog.chapter;

import com.novelrealm.module.catalog.failure.CatalogErrorKind;


public class ChapterNotFoundException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    public ChapterNotFoundException(Long id) {
        super(com.novelrealm.module.catalog.failure.CatalogErrorKind.CHAPTER_NOT_FOUND);
    }
}
