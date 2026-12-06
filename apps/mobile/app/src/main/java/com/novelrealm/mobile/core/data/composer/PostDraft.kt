package com.novelrealm.mobile.core.data.composer

import com.novelrealm.client.model.CreateSocialPostRequest
import com.novelrealm.client.model.PostMediaRequest
import com.novelrealm.mobile.core.data.passage.CardPassage
import java.util.UUID
import kotlinx.serialization.Serializable

/**
 * The one post a member is writing: their words, at most one attachment (a card or up to [MAX_IMAGES] images), an
 * optional book, and whether they declare it a [spoiler]. [key] is born with the draft and identifies its publication,
 * so that a retry never posts twice.
 */
@Serializable
data class PostDraft(
    val key: String = UUID.randomUUID().toString(),
    val text: String = "",
    val book: DraftBook? = null,
    val card: DraftCard? = null,
    val images: List<DraftImage> = emptyList(),
    val spoiler: Boolean = false,
) {
    /** Nothing worth keeping: no words and no attachment. A book alone is not a post. */
    val isEmpty: Boolean get() = text.isBlank() && card == null && images.isEmpty()

    val canPublish: Boolean get() = !isEmpty && text.length <= MAX_TEXT

    /**
     * What the server receives: a card carries its own book, so the book goes only with words or images. A post that is
     * no spoiler leaves the flag out, as the app did before it, so that the server reads a retry as the same request.
     */
    fun request(): CreateSocialPostRequest = CreateSocialPostRequest(
        chapterId = book?.chapterId?.takeUnless { card != null || book.wholeNovel },
        media = images.mapNotNull { image -> image.mediaId?.let { PostMediaRequest(it, image.alt.ifBlank { null }) } }
            .ifEmpty { null },
        novelId = book?.novelId?.takeUnless { card != null },
        quoteId = card?.quoteId,
        spoiler = true.takeIf { spoiler },
        text = text.trim().ifBlank { null },
    )

    companion object {
        const val MAX_TEXT = 1_000
        const val COUNTER_FROM = 900
        const val MAX_IMAGES = 4
    }
}

/**
 * The book of a post. [chapterNumber] is the chapter it names, the last the member read until they pick another, and
 * [chapterTitle] its title when known; [wholeNovel] widens the post to the novel, which veils nobody. A card locks the
 * book to its quote's chapter.
 */
@Serializable
data class DraftBook(
    val novelId: Long,
    val title: String,
    val cover: String? = null,
    val chapterId: Long? = null,
    val chapterNumber: Int? = null,
    val wholeNovel: Boolean = false,
    val locked: Boolean = false,
    val chapterTitle: String? = null,
) {
    /** The chapter the post hangs on, which veils it from the readers behind; null for the whole novel. */
    val veilingChapter: Int? get() = chapterNumber.takeUnless { wholeNovel }
}

/** A quote of the member, attached as its card: La Forge prints it, the server reads its text. */
@Serializable
data class DraftCard(val quoteId: Long, val passage: CardPassage)

/**
 * A picture of the gallery, re-encoded on this device into [path], and the words a screen reader says for it. [mediaId]
 * is set once the server keeps it, so a retry never uploads it twice.
 */
@Serializable
data class DraftImage(val path: String, val width: Int, val height: Int, val alt: String = "",
    val mediaId: Long? = null)
