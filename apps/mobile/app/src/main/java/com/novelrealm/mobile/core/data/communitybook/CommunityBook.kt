package com.novelrealm.mobile.core.data.communitybook

import com.novelrealm.client.model.ChapterRefResponse
import com.novelrealm.client.model.NovelRefResponse
import com.novelrealm.mobile.core.data.sheetreport.DecimalNumberSerializer
import java.math.BigDecimal
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule

/** A book the community names, which opens on the phone's database: a novel, or a chapter of one. */
sealed interface CommunityBook

/**
 * A novel the community names: the server's work [serverNovelId], and its locator [ref] when the payload carried one,
 * the edition with its site family and its address, which find the novel on the phone or make it there.
 */
data class CommunityNovel(val serverNovelId: Long, val ref: NovelRefResponse? = null) : CommunityBook

/**
 * A novel the community names by its site and its address alone, as a shared shelf lists one the catalogue does not
 * hold yet: [source] is the site family the devices sync it under, and [title] and [cover] make it on a phone that
 * lacks it. It opens unlinked, until the link lane reports it.
 */
data class SiteNovel(val source: String, val address: String, val title: String, val cover: String? = null) :
    CommunityBook

/**
 * A chapter of [novel] the community names: the server's [serverChapterId] and its locator [ref] when the payload
 * carried one, the passage [block] and the [commentId] to show, where the passage was written ([anchor]), and whether
 * the discussion under the chapter opens.
 */
data class CommunityChapter(
    val novel: CommunityNovel,
    val serverChapterId: Long,
    val ref: ChapterRefResponse? = null,
    val block: Int? = null,
    val commentId: Long? = null,
    val anchor: String? = null,
    val openComments: Boolean = false,
) : CommunityBook

/** Where a book of the community opens on the phone: a local novel, or a local chapter at the place asked. */
sealed interface OpenedBook {
    data class Novel(val novelId: Long) : OpenedBook

    data class Chapter(
        val chapterId: Long,
        val block: Int? = null,
        val commentId: Long? = null,
        val anchor: String? = null,
        val openComments: Boolean = false,
    ) : OpenedBook
}

/** The chapter [chapterId] of the phone at the place [chapter] asks for. */
internal fun CommunityChapter.openedAt(chapterId: Long): OpenedBook =
    OpenedBook.Chapter(chapterId, block, commentId, anchor, openComments)

private val refJson = Json {
    ignoreUnknownKeys = true
    serializersModule = SerializersModule { contextual(BigDecimal::class, DecimalNumberSerializer) }
}

/** The locators a push carries as JSON strings, and an intent keeps the same way. */
object CommunityRefs {
    fun encode(ref: NovelRefResponse?): String? = ref?.let(refJson::encodeToString)

    fun encode(ref: ChapterRefResponse?): String? = ref?.let(refJson::encodeToString)

    fun novel(json: String?): NovelRefResponse? =
        json?.let { runCatching { refJson.decodeFromString<NovelRefResponse>(it) }.getOrNull() }

    fun chapter(json: String?): ChapterRefResponse? =
        json?.let { runCatching { refJson.decodeFromString<ChapterRefResponse>(it) }.getOrNull() }
}
