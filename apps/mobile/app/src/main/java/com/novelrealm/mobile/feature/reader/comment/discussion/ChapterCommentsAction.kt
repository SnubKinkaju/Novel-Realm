package com.novelrealm.mobile.feature.reader.comment.discussion

import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.UserSearchResponse

sealed interface ChapterCommentsAction {
    data object Retry : ChapterCommentsAction

    /** Loads the next threads, on a button rather than on scroll: nobody wants a page end that grows by itself. */
    data object LoadMore : ChapterCommentsAction

    data object Send : ChapterCommentsAction

    /** The root id is null when the message is itself a root. */
    data class Delete(val comment: ChapterCommentResponse, val rootId: Long?) : ChapterCommentsAction

    /** Sets or removes an emoji; the server decides which, and its answer is applied as it comes, without guessing. */
    data class React(val commentId: Long, val emoji: String) : ChapterCommentsAction

    /** Sets, switches or removes a vote; the server decides which, and its answer is applied as it comes. */
    data class Vote(val commentId: Long, val value: Int) : ChapterCommentsAction

    data class OpenUser(val userId: Long) : ChapterCommentsAction

    /** What the composer does with its draft: none of it reaches the server before [Send]. */
    sealed interface Composer : ChapterCommentsAction

    data object StartNewThread : Composer

    /**
     * A reply in the thread of [rootId]. [mention] is true when it aims at a reply, whose author is then mentioned in
     * the draft, so that they are notified as well as the author of the thread.
     */
    data class StartReply(val rootId: Long, val toUserId: Long?, val toPseudo: String?, val mention: Boolean) : Composer

    data class StartEdit(val comment: ChapterCommentResponse, val rootId: Long?) : Composer

    data class ChangeDraft(val draft: String) : Composer

    data object CloseComposer : Composer

    /** Puts the chosen pseudo in place of the `@` being typed, and remembers whom it designates. */
    data class PickMention(val user: UserSearchResponse) : Composer

    data object OpenGifPicker : Composer

    data object CloseGifPicker : Composer

    data class AttachGif(val gif: GifResponse) : Composer

    data object RemoveGif : Composer
}

/** The pseudo a reply opens its draft on, when it aims at someone to mention. */
internal val ChapterCommentsAction.StartReply.mentionedPseudo: String?
    get() = toPseudo?.takeIf { mention && it.isNotBlank() }
