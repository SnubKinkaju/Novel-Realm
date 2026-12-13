package com.novelrealm.mobile.feature.socialfeed.composer

import android.net.Uri
import com.novelrealm.client.model.AnchorNovelResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.ComposerContextResponse
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.composer.DraftBook
import com.novelrealm.mobile.core.data.composer.DraftCard
import com.novelrealm.mobile.core.data.composer.DraftImage
import com.novelrealm.mobile.core.data.composer.PostDraft
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.novel.chapterLine
import com.novelrealm.mobile.feature.socialfeed.composertools.AudienceLine
import com.novelrealm.mobile.feature.socialfeed.composertools.BookCardLine

enum class ComposerSheet { Rules, Book, Cards, Chapter }

/**
 * The composer: the draft, the member's own face and name beside it, whether they accepted the rules and may post
 * images, the sheet open, and what those sheets list: the novels read last ([recent], one row per novel), the novels
 * the [query] finds, the quotes, and the chapters of the novel named. [loaded] once the server answered, so that the
 * field takes the keyboard only after the rules; [closed] once the post left.
 */
data class ComposerUiState(
    val draft: PostDraft = PostDraft(),
    val context: ComposerContextResponse? = null,
    val sheet: ComposerSheet? = null,
    val novels: List<AnchorNovelResponse> = emptyList(),
    val quotes: List<QuoteResponse>? = null,
    val encoding: Boolean = false,
    val accepting: Boolean = false,
    val message: UiText? = null,
    val closed: Boolean = false,
    val me: UserResponse? = null,
    val loaded: Boolean = false,
    val recent: List<HistoryEntryResponse>? = null,
    val query: String = "",
    val chapters: List<ChapterResponse>? = null,
) {
    val canPublish: Boolean get() = draft.canPublish && !encoding && context?.termsAccepted != false

    /** « Photo »: not with a card nor past four images. */
    val canAddImages: Boolean get() = draft.card == null && draft.images.size < PostDraft.MAX_IMAGES && !encoding

    /** « Carte »: not with images. */
    val canAddCard: Boolean get() = draft.images.isEmpty() && !encoding

    /** « Roman »: not with a card, which holds the book to its quote's chapter. */
    val canAnchor: Boolean get() = draft.card == null

    /** A new account may not post images yet: Photo then says so, without opening the gallery for nothing. */
    val imagesAllowed: Boolean get() = context?.imagesAllowed != false

    /** The card of the novel under the words; a quote's card shows its book already. */
    val bookCard: BookCardLine? get() = draft.book?.takeIf { draft.card == null }?.let {
        BookCardLine(it.title, it.cover, bookLine(it))
    }

    /** One quiet line under the post says who will see it: nobody else while declared a spoiler, else the readers. */
    val audience: AudienceLine? get() = when {
        draft.spoiler -> AudienceLine(UiText.Resource(R.string.feed_spoiler_audience), declared = true)
        else -> draft.book?.veilingChapter?.let {
            AudienceLine(UiText.Resource(R.string.feed_spoiler_chapter_audience, listOf(it)))
        }
    }

    /** The novels the sheet lists: those read last while nothing is typed, else those the search finds. */
    val linkable: List<AnchorNovelResponse>? get() = novels.takeIf { query.isNotBlank() || recent?.isEmpty() == true }
}

/** « Ch. 9 · Le phare », « Ch. 9 » while its title is unknown, or « Roman entier ». */
internal fun bookLine(book: DraftBook): UiText =
    book.veilingChapter?.let { chapterLine(book.chapterTitle.orEmpty(), it, short = true) }
        ?: UiText.Resource(R.string.ui_chapter_whole_novel_label)

sealed interface ComposerAction {
    data class Write(val text: String) : ComposerAction
    data class AddImages(val uris: List<Uri>) : ComposerAction
    data class RemoveImage(val index: Int) : ComposerAction
    data class PickCard(val quote: QuoteResponse) : ComposerAction
    data object RemoveCard : ComposerAction
    data class PickBook(val novel: AnchorNovelResponse) : ComposerAction
    data class PickRecent(val read: HistoryEntryResponse) : ComposerAction
    data object RemoveBook : ComposerAction

    /** A chapter of the novel named, or null for the whole novel. */
    data class PickChapter(val chapter: ChapterResponse?) : ComposerAction
    data object ToggleSpoiler : ComposerAction
    data class Open(val sheet: ComposerSheet?) : ComposerAction
    data class SearchNovels(val query: String) : ComposerAction
    data object AcceptTerms : ComposerAction
    data object Publish : ComposerAction
    data object Save : ComposerAction
    data object ClearMessage : ComposerAction
}

/** The card of a quote, which replaces any image and fixes the book to the quote's chapter. */
internal fun PostDraft.withCard(quoteId: Long, passage: CardPassage): PostDraft = copy(
    card = DraftCard(quoteId, passage), images = emptyList(),
    book = DraftBook(passage.novelId, passage.novel, passage.cover, chapterNumber = passage.chapter, locked = true,
        chapterTitle = passage.chapterTitle),
)

internal fun PostDraft.withoutCard(): PostDraft = copy(card = null, book = book?.copy(locked = false))

/** A novel the search found, at the furthest chapter the member read, or the whole of it when they read none. */
internal fun PostDraft.withBook(novel: AnchorNovelResponse): PostDraft {
    if (card != null) return this

    return copy(book = DraftBook(novel.novelId, novel.title, novel.coverImageUrl, novel.chapterId, novel.chapterNumber,
        wholeNovel = novel.chapterId == null))
}

/** A novel read lately, at the chapter read last. */
internal fun PostDraft.withRecent(read: HistoryEntryResponse): PostDraft {
    if (card != null) return this

    return copy(book = DraftBook(read.novelId, read.novelTitle, read.novelCoverImageUrl, read.chapterId,
        read.chapterNumber, chapterTitle = read.chapterTitle))
}

/** Another chapter of the novel named, or the whole novel when [chapter] is null; a card's book does not move. */
internal fun PostDraft.withChapter(chapter: ChapterResponse?): PostDraft {
    val current = book?.takeUnless { it.locked } ?: return this
    val picked = chapter?.let {
        current.copy(chapterId = it.id, chapterNumber = it.chapterNumber, chapterTitle = it.title, wholeNovel = false)
    } ?: current.copy(wholeNovel = true)

    return copy(book = picked)
}

/** New images after those already there, at most four; they replace a card. */
internal fun PostDraft.withImages(added: List<DraftImage>): PostDraft =
    copy(images = (images + added).take(PostDraft.MAX_IMAGES), card = null, book = book?.copy(locked = false))

/** The novels of the history, newest first, each once, at the chapter read last. */
internal fun recentReads(history: List<HistoryEntryResponse>, limit: Int): List<HistoryEntryResponse> =
    history.distinctBy { it.novelId }.take(limit)
