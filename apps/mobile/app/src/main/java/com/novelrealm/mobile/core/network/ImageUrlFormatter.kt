package com.novelrealm.mobile.core.network

import com.novelrealm.mobile.BuildConfig

private val ABSOLUTE_URL_SCHEMES = listOf("http://", "https://", "file://", "content://")

/**
 * The URL to load an image path the API returned: an upload of the server (`/uploads/...`, public, relative to the API)
 * gets the API's base, an external cover already absolute is kept as it is.
 */
fun resolveImageUrl(path: String?): String? = when {
    path.isNullOrBlank() -> null
    ABSOLUTE_URL_SCHEMES.any { path.startsWith(it) } -> path
    else -> BuildConfig.BASE_URL.trimEnd('/') + "/" + path.removePrefix("/")
}
