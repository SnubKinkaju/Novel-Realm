package com.novelrealm.mobile.data.remote.dto.catalog

import kotlinx.serialization.Serializable

private const val UNTITLED_CHAPTER_PREFIX = "Chapitre "

/** A chapter without its content. */
@Serializable
data class ChapterDto(
    val id: Long,
    val novelId: Long,
    val chapterNumber: Int,
    val title: String? = null,
)

@Serializable
data class ChapterDetailDto(
    val id: Long,
    val novelId: Long,
    val chapterNumber: Int,
    val title: String? = null,
    val content: String = "",
    val createdAt: String? = null,
)

/** The title to show: a chapter's title is optional and sometimes blank, and every screen falls back the same way. */
val ChapterDto.displayTitle: String
    get() = displayTitle(title, chapterNumber)

val ChapterDetailDto.displayTitle: String
    get() = displayTitle(title, chapterNumber)

private fun displayTitle(title: String?, chapterNumber: Int): String =
    title?.takeIf { it.isNotBlank() } ?: "$UNTITLED_CHAPTER_PREFIX$chapterNumber"
