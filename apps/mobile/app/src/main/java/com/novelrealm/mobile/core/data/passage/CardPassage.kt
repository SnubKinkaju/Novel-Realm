package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.client.model.SocialPostResponse
import kotlinx.serialization.Serializable

@Serializable
data class CardPassage(
    val original: String,
    val novelId: Long,
    val novel: String,
    val cover: String?,
    val chapter: Int,
    val chapterTitle: String,
    val author: String? = null,
) {
    /** The card a message carries for the owner's quote [quoteId] of this passage. */
    fun messageShare(quoteId: Long) = MessageShareResponse(blockIndex = null, chapterId = null, chapterNumber = chapter,
        coverUrl = cover, novelId = novelId, novelTitle = novel, quoteId = quoteId, quoteText = original,
        spoiler = false, spoilerHidden = false)

    companion object {
        fun from(quote: QuoteResponse): CardPassage = CardPassage(
            quote.quotedText,
            quote.novelId,
            quote.novelTitle,
            quote.novelCoverUrl,
            quote.chapterNumber,
            quote.chapterTitle,
            quote.novelAuthor,
        )

        /** The passage a quote post prints, from its quoted words and its book; null for another post. */
        fun from(post: SocialPostResponse): CardPassage? {
            val quoted = post.content?.quotedText?.takeIf { it.isNotBlank() }
            val book = post.book

            if (quoted == null || book == null) return null

            return CardPassage(quoted, book.novelId, book.title, book.coverImageUrl, book.chapterNumber ?: 0,
                book.chapterTitle.orEmpty(), book.author)
        }
    }
}
