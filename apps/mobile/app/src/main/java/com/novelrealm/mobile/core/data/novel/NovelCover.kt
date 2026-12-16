package com.novelrealm.mobile.core.data.novel

import kotlin.time.Instant

/**
 * What the image loader needs to draw a novel's cover from any list: the novel, its source, the address of the cover,
 * the time the cover cache last changed, which keys the cached bitmap, and the sha256 of its custom cover if any.
 */
data class NovelCover(
    val novelId: Long,
    val sourceId: Long,
    val isNovelFavorite: Boolean,
    val url: String?,
    val lastModified: Instant?,
    val customCover: String? = null,
)

/** Mihon's asMangaCover. */
fun Novel.asNovelCover(): NovelCover = NovelCover(id, source, favorite, thumbnailUrl, coverLastModified, customCover)

/** The cover when there is one to fetch, a custom cover or an address; null draws the missing cover at once. */
fun NovelCover.fetchable(): NovelCover? = takeIf { url != null || customCover != null }
