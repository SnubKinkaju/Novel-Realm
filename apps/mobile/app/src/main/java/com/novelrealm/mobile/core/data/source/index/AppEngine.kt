package com.novelrealm.mobile.core.data.source.index

/**
 * What this build of the app can read of the extensions. A file whose `schema` or `minAppEngine` is higher was
 * written for a newer app: it stays unavailable here rather than half read.
 */
object AppEngine {

    /** The shape of the index, theme and site files this build decodes. */
    const val FILE_SCHEMA = 1

    /** Raised with each release whose Kotlin the files may need, such as a new theme engine or a new site class. */
    const val VERSION = 2
}
