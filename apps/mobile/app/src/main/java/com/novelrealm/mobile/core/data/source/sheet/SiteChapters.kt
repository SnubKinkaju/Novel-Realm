package com.novelrealm.mobile.core.data.source.sheet

import com.novelrealm.mobile.core.data.source.novel.SChapter

/**
 * The chapters a site has given so far of a novel, in its order, the newest first on a site that lists them so: the
 * whole list once [complete]; with [failure], what arrived before the site failed.
 */
data class SiteChapters(val chapters: List<SChapter>, val complete: Boolean, val failure: Throwable? = null)
