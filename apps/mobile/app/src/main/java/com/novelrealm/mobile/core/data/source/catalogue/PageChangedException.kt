package com.novelrealm.mobile.core.data.source.catalogue

import com.novelrealm.mobile.core.sitenetwork.sites.SiteException

/**
 * A page of the site at [url] lacks [what] its source reads, such as the title of a novel: the site changed its HTML,
 * and a new revision of its file fixes the source without an update of the app.
 */
class PageChangedException(url: String, val what: String, cause: Throwable? = null) :
    SiteException(url, "The page $url has no $what where its source looks for it", cause)
