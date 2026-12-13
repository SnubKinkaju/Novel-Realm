package com.novelrealm.mobile.feature.reader.comment.discussion

import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.gif.GifFavoriteSet
import com.novelrealm.mobile.core.ui.mention.replaceMention
import com.novelrealm.mobile.core.ui.mentionpicker.MentionSuggestionsUiState
import com.novelrealm.mobile.core.ui.noticequeue.PendingCommit

/** What the composer is doing, one thing at a time: a message cannot be edited while another one is answered. */
sealed interface ComposerTarget {
    data object NewThread : ComposerTarget

    data class Reply(val rootId: Long, val toPseudo: String?, val toCommentId: Long = rootId) : ComposerTarget

    data class Edit(val comment: ChapterCommentResponse, val rootId: Long?) : ComposerTarget
}

/** The title of a list of comments, the chapter's or a paragraph's, with its count once there is one. */
internal fun commentsTitle(count: Long): UiText = if (count > 0) {
    UiText.Plural(R.plurals.reader_comment_count_title, count.toInt())
} else {
    UiText.Resource(R.string.reader_passage_title)
}

data class ChapterCommentsUiState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val threads: List<ChapterCommentResponse> = emptyList(),
    /** Every message of the chapter, replies included: the count of the heading. */
    val total: Long = 0,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val composerOpen: Boolean = false,
    val draft: String = "",
    val caret: Int = draft.length,
    val arrivals: Set<Long> = emptySet(),
    val removals: List<PendingCommit<Long>> = emptyList(),
    val target: ComposerTarget = ComposerTarget.NewThread,
    val isSending: Boolean = false,
    /** The failure of an action on the list (deleting, reacting, voting, seeing more), shown with the list. */
    val actionError: UiText? = null,
    /** The failure of sending, shown in the composer, which keeps the draft. */
    val sendError: UiText? = null,
    val mentions: MentionSuggestionsUiState = MentionSuggestionsUiState.Closed,
    val gifAvailable: Boolean = false,
    val gifPickerOpen: Boolean = false,
    /** The GIF attached to the draft, never in an edit: a GIF is not edited. */
    val attachedGif: GifResponse? = null,
    /** The reader's favourite GIFs, for the heart on each GIF of the messages. */
    val gifFavorites: GifFavoriteSet = GifFavoriteSet(),
    val highlightedCommentId: Long? = null,
    val myUserId: Long? = null,
    val myAvatarUrl: String? = null,
    val myPseudo: String? = null,
) {
    /** A GIF alone is enough to send, except in an edit, where only the text counts. */
    val canSend: Boolean
        get() = !isSending && (draft.isNotBlank() || (attachedGif != null && target !is ComposerTarget.Edit))

    /** A GIF joins a new message only, one per message: an edit changes the text alone. */
    val canAttachGif: Boolean
        get() = gifAvailable && attachedGif == null && target !is ComposerTarget.Edit

    /** Whether the loaded threads hold the message [commentId], root or reply. */
    fun holds(commentId: Long): Boolean = threads.any { root -> root.id == commentId ||
        root.replies.any { it.id == commentId } }
}

/** The state once the composer did [action] to its draft. */
internal fun ChapterCommentsUiState.afterComposer(action: ChapterCommentsAction.Composer): ChapterCommentsUiState {
    if (resumesDraft(action)) return copy(composerOpen = true)

    return when (action) {
        is ChapterCommentsAction.ChangeDraft -> copy(draft = action.draft, caret = action.caret, sendError = null)
        ChapterCommentsAction.StartNewThread -> withComposerOpen(ComposerTarget.NewThread, draft = "")
        is ChapterCommentsAction.StartReply -> withComposerOpen(
            target = ComposerTarget.Reply(action.rootId, action.toPseudo, action.toCommentId),
            draft = action.mentionedPseudo?.let { "@$it " }.orEmpty(),
        )
        is ChapterCommentsAction.StartEdit ->
            withComposerOpen(ComposerTarget.Edit(action.comment, action.rootId), action.comment.body.orEmpty())
        ChapterCommentsAction.CloseComposer -> withComposerClosed()
        is ChapterCommentsAction.PickMention ->
            replaceMention(draft, caret, action.user.pseudo).let { edit ->
                copy(draft = edit.text, caret = edit.caret, mentions = MentionSuggestionsUiState.Closed)
            }
        ChapterCommentsAction.DismissMentions -> copy(mentions = MentionSuggestionsUiState.Closed)
        is ChapterCommentsAction.Attachment -> afterAttachment(action)
    }
}

/** The composer opened on [target] with [draft], clear of the previous attempt. */
internal fun ChapterCommentsUiState.withComposerOpen(target: ComposerTarget, draft: String) = copy(
    composerOpen = true,
    target = target,
    draft = draft,
    caret = draft.length,
    sendError = null,
    mentions = MentionSuggestionsUiState.Closed,
    attachedGif = null,
)

internal fun ChapterCommentsUiState.resumesDraft(action: ChapterCommentsAction.Composer): Boolean = when (action) {
    ChapterCommentsAction.StartNewThread -> target == ComposerTarget.NewThread && hasDraft
    is ChapterCommentsAction.StartReply ->
        target == ComposerTarget.Reply(action.rootId, action.toPseudo, action.toCommentId) && hasDraft
    else -> false
}

private val ChapterCommentsUiState.hasDraft: Boolean
    get() = draft.isNotBlank() || attachedGif != null

internal fun ChapterCommentsUiState.withComposerClosed(): ChapterCommentsUiState {
    val closed = copy(
        composerOpen = false,
        sendError = null,
        mentions = MentionSuggestionsUiState.Closed,
        gifPickerOpen = false,
    )

    return if (target is ComposerTarget.Edit) closed.withDraftCleared() else closed
}

private fun ChapterCommentsUiState.withDraftCleared() =
    copy(target = ComposerTarget.NewThread, draft = "", caret = 0, attachedGif = null)

internal fun ChapterCommentsUiState.withPublished(created: ChapterCommentResponse, rootId: Long?) =
    withComposerClosed().withDraftCleared().copy(
        isSending = false,
        threads = threads.withCreated(created, rootId),
        total = total + 1,
        highlightedCommentId = created.id,
    )

internal fun ChapterCommentsUiState.withEdited(updated: ChapterCommentResponse, rootId: Long?) =
    withComposerClosed().withDraftCleared().copy(
        isSending = false,
        threads = threads.withReplaced(updated, rootId),
        highlightedCommentId = updated.id,
    )

/** The state once the message [commentId] is deleted on the server. */
internal fun ChapterCommentsUiState.withDeleted(commentId: Long, rootId: Long?) = copy(
    threads = threads.withoutComment(commentId, rootId),
    total = (total - threads.messagesRemovedBy(commentId, rootId)).coerceAtLeast(0),
)

private fun ChapterCommentsUiState.afterAttachment(action: ChapterCommentsAction.Attachment) = when (action) {
    ChapterCommentsAction.OpenGifPicker -> copy(gifPickerOpen = true)
    ChapterCommentsAction.CloseGifPicker -> copy(gifPickerOpen = false)
    is ChapterCommentsAction.AttachGif -> copy(attachedGif = action.gif, gifPickerOpen = false)
    ChapterCommentsAction.RemoveGif -> copy(attachedGif = null)
}

/**
 * Once the highlight was [shown], no comment keeps it; otherwise the arrivals are shown and the first of them takes it.
 */
internal fun ChapterCommentsUiState.withHighlight(shown: Boolean): ChapterCommentsUiState =
    if (shown) copy(highlightedCommentId = null)
    else copy(arrivals = emptySet(), highlightedCommentId = arrivals.firstOrNull())
