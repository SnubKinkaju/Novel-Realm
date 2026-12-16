package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.NovelRefResponse
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.client.model.SocialPostResponse
import kotlinx.serialization.Serializable

/**
 * The passage a quote card prints, and its book: the server's novel, its title and cover, the chapter, and the
 * locator [novelRef] of the edition the quote was taken from, which opens the novel on the phone.
 */
@Serializable
data class CardPassage(
    val original: String,
    val novelId: Long,
    val novel: String,
    val cover: String?,
    val chapter: Int,
    val chapterTitle: String,
    val author: String? = null,
    val novelRef: NovelRefResponse? = null,
) {
    /** The card a message carries for the owner's quote [quoteId] of this passage. */
    fun messageShare(quoteId: Long) = MessageShareResponse(blockIndex = null, chapterId = null, chapterNumber = chapter,
        coverUrl = cover, novelId = novelId, novelTitle = novel, quoteId = quoteId, quoteText = original,
        spoiler = false, spoilerHidden = false, chapterRef = null, novelRef = novelRef)

    companion object {
        fun from(quote: QuoteResponse): CardPassage = CardPassage(
            quote.quotedText,
            quote.novelId,
            quote.novelRef?.title ?: quote.novelTitle,
            quote.novelRef?.cover ?: quote.novelCoverUrl,
            quote.chapterNumber,
            quote.chapterTitle,
            quote.novelAuthor,
            quote.novelRef,
        )

        /** The passage a quote post prints, from its quoted words and its book; null for another post. */
        fun from(post: SocialPostResponse): CardPassage? {
            val quoted = post.content?.quotedText?.takeIf { it.isNotBlank() }
            val book = post.book

            if (quoted == null || book == null) return null

            return CardPassage(quoted, book.novelId, book.title, book.coverImageUrl, book.chapterNumber ?: 0,
                book.chapterTitle.orEmpty(), book.author, book.novelRef)
        }
    }
}
