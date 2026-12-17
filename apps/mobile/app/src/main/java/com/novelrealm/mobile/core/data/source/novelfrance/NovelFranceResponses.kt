package com.novelrealm.mobile.core.data.source.novelfrance

import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl

/** Rankings give only a total. A search also tells whether to continue, even on a short page. */
@Serializable
internal data class NovelFranceResults(
    val novels: List<NovelFranceBook>,
    val total: Int,
    val hasMore: Boolean? = null,
) {
    fun page(origin: HttpUrl, nextOffset: Int): NovelsPage =
        NovelsPage(novels.map { it.toNovel(origin) }, hasMore ?: (nextOffset < total))
}

/** The home page groups recent releases by novel before applying the offset. */
@Serializable
internal data class NovelFranceUpdates(val data: List<NovelFranceBook>, val hasMore: Boolean)

@Serializable
internal data class NovelFranceGenre(val name: String, val slug: String)

@Serializable
internal data class NovelFranceBook(
    val slug: String,
    val title: String,
    val coverImage: String? = null,
    val author: String? = null,
    val status: String? = null,
    val description: String? = null,
    val genres: List<NovelFranceGenre> = emptyList(),
    val alternativeTitles: String? = null,
)

internal fun NovelFranceBook.toNovel(origin: HttpUrl, initialized: Boolean = false): SNovel = SNovel(
    url = NOVEL_PATH + slug,
    title = title,
    thumbnailUrl = coverImage?.takeIf { it.isNotBlank() }?.let { origin.resolve(it)?.toString() },
    author = author?.ifBlank { null },
    status = when (status) {
        "ONGOING" -> SNovel.Status.ONGOING
        "COMPLETED" -> SNovel.Status.COMPLETED
        "HIATUS" -> SNovel.Status.ON_HIATUS
        else -> SNovel.Status.UNKNOWN
    },
    description = description?.ifBlank { null },
    genres = genres.map { it.name }.filter(String::isNotBlank),
    altTitles = alternativeTitles.orEmpty().split(" / ", "\n").map(String::trim)
        .filter { it.isNotEmpty() && it != title }.distinct(),
    initialized = initialized,
)
