package com.novelrealm.mobile.data.remote.dto.discussion

import kotlinx.serialization.Serializable

private const val PASSAGE_KIND = "PASSAGE"

/**
 * A comment of the signed-in user, in the feed of all of them. [kind] decides where a tap leads, the chapter's comments
 * or the passage's thread at [blockIndex], and which route deletes it. [blockIndex] is resolved against the current
 * version of the chapter; [passageExcerpt] is null when the passage left the chapter after a new ingestion.
 */
@Serializable
data class MyCommentDto(
    val kind: String = "",
    val id: Long,
    val body: String? = null,
    val gifUrl: String? = null,
    val gifPreviewUrl: String? = null,
    val spoiler: Boolean = false,
    val reply: Boolean = false,
    val novelId: Long? = null,
    val novelTitle: String? = null,
    val novelCoverUrl: String? = null,
    val chapterId: Long? = null,
    val chapterNumber: Int = 0,
    val chapterTitle: String? = null,
    val blockIndex: Int? = null,
    val passageExcerpt: String? = null,
    val createdAt: String? = null,
) {

    val isPassage: Boolean get() = kind == PASSAGE_KIND
}
