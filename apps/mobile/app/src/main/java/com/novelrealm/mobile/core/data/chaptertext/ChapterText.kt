package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import kotlinx.serialization.Serializable

/**
 * The text of a chapter as the reader shows it and a download keeps it, whichever place it was read from: the site of
 * its edition or the server. Its fields bear the names of the server's chapter, so that the downloads written before
 * it, which hold the server's chapter, read as one; those name no edition, and are of the first edition of the novel.
 */
@Serializable
data class ChapterText(
    val id: Long,
    val novelId: Long,
    val chapterNumber: Int,
    val title: String,
    val content: String,
    val createdAt: String = "",
    val editionId: Long? = null,
    val address: String? = null,
)

fun ChapterDetailResponse.toChapterText(): ChapterText =
    ChapterText(id, novelId, chapterNumber, title, content, createdAt)

/** [chapter] with the text [content], read from the site or the server. */
fun chapterText(chapter: ChapterResponse, content: String): ChapterText = ChapterText(
    id = chapter.id,
    novelId = chapter.novelId,
    chapterNumber = chapter.chapterNumber,
    title = chapter.title,
    content = content,
    createdAt = chapter.createdAt,
    editionId = chapter.editionId,
    address = chapter.address,
)
