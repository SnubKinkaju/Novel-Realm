package com.novelrealm.mobile.data.remote.dto.passage

import kotlinx.serialization.Serializable

/** A quote of the collection. [quotedText] was frozen when taken, so that it stays readable if the chapter changes. */
@Serializable
data class QuoteDto(
    val id: Long,
    val quotedText: String = "",
    val novelId: Long,
    val novelTitle: String = "",
    val novelCoverUrl: String? = null,
    val chapterId: Long,
    val chapterNumber: Int = 0,
    val chapterTitle: String? = null,
    val createdAt: String? = null,
)

/** The coordinates of a quote, never its text: the server takes the passage from the chapter and freezes it. */
@Serializable
data class CreateQuoteRequestDto(
    val blockIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
)

/** Where to find a quote today. When [alive] is false, its block left the chapter and the quote cannot be reached. */
@Serializable
data class QuoteAnchorDto(
    val alive: Boolean = false,
    val blockIndex: Int = NO_BLOCK_INDEX,
    val chapterId: Long,
    val novelId: Long,
)

@Serializable
data class NovelQuoteCountDto(
    val novelId: Long,
    val novelTitle: String = "",
    val count: Long = 0,
)
