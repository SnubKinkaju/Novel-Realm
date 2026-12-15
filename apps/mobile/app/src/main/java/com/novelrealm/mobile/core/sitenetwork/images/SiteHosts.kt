package com.novelrealm.mobile.core.sitenetwork.images

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val WWW = "www."

/**
 * The site each host belongs to, from the [addresses] of each site, by its key: the host of its address or of a
 * mirror, `www.` aside, and every host under it, such as the server of its images. The first site keeps a host two
 * sites share.
 */
class SiteHosts(addresses: Map<String, List<String>>) {

    private val byHost: Map<String, String> = buildMap {
        addresses.forEach { (site, urls) ->
            urls.mapNotNull { it.toHttpUrlOrNull()?.host?.removePrefix(WWW) }.forEach { putIfAbsent(it, site) }
        }
    }

    /** The key of the site at [host] or at a host above it, null when no site is there. */
    fun siteAt(host: String): String? =
        generateSequence(host.removePrefix(WWW)) { it.substringAfter('.', "").ifEmpty { null } }
            .firstNotNullOfOrNull(byHost::get)
}
