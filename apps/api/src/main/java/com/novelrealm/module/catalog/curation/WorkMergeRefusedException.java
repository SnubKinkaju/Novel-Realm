package com.novelrealm.module.catalog.curation;

import com.novelrealm.module.catalog.failure.CatalogErrorKind;
import com.novelrealm.platform.web.ApiException;

/** A merge the rules refuse: a work into itself, a work a merge absorbed already, or two works of the ingestion. */
class WorkMergeRefusedException extends ApiException {

    private static final long serialVersionUID = 1L;

    WorkMergeRefusedException(CatalogErrorKind reason) {
        super(reason);
    }
}
