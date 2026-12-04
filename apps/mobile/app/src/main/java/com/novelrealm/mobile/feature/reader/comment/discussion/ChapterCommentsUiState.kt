package com.novelrealm.mobile.feature.reader.comment.discussion

import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.mobile.core.ui.mention.applyMention

/** What the composer is doing, one thing at a time: a message cannot be edited while another one is answered. */
sealed interface ComposerTarget {
    data object NewThread : ComposerTarget

    data class Reply(val rootId: Long, val toPseudo: String?) : ComposerTarget

    data class Edit(val comment: ChapterCommentResponse, val rootId: Long?) : ComposerTarget
}

data class ChapterCommentsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val threads: List<ChapterCommentResponse> = emptyList(),
    /** Every message of the chapter, replies included: the count of the heading. */
    val total: Long = 0,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val composerOpen: Boolean = false,
    val draft: String = "",
    val target: ComposerTarget = ComposerTarget.NewThread,
    val isSending: Boolean = false,
    /** The failure of an action on the list (deleting, reacting, voting, seeing more), shown with the list. */
    val actionError: String? = null,
    /** The failure of sending, shown in the composer, which keeps the draft. */
    val sendError: String? = null,
    val mentionSuggestions: List<UserSearchResponse> = emptyList(),
    val gifAvailable: Boolean = false,
    val gifPickerOpen: Boolean = false,
    /** The GIF attached to the draft, never in an edit: a GIF is not edited. */
    val attachedGif: GifResponse? = null,
) {
    /** A GIF alone is enough to send, except in an edit, where only the text counts. */
    val canSend: Boolean
        get() = !isSending && (draft.isNotBlank() || (attachedGif != null && target !is ComposerTarget.Edit))

    /** A GIF joins a new message only, one per message: an edit changes the text alone. */
    val canAttachGif: Boolean
        get() = gifAvailable && attachedGif == null && target !is ComposerTarget.Edit
}

/** The state once the composer did [action] to its draft. */
internal fun ChapterCommentsUiState.afterComposer(action: ChapterCommentsAction.Composer): ChapterCommentsUiState =
    when (action) {
        is ChapterCommentsAction.ChangeDraft -> copy(draft = action.draft, sendError = null)
        ChapterCommentsAction.StartNewThread -> withComposerOpen(ComposerTarget.NewThread, draft = "")
        is ChapterCommentsAction.StartReply -> withComposerOpen(
            target = ComposerTarget.Reply(action.rootId, action.toPseudo),
            draft = action.mentionedPseudo?.let { "@$it " }.orEmpty(),
        )
        is ChapterCommentsAction.StartEdit ->
            withComposerOpen(ComposerTarget.Edit(action.comment, action.rootId), action.comment.body.orEmpty())
        ChapterCommentsAction.CloseComposer -> withComposerClosed()
        is ChapterCommentsAction.PickMention ->
            copy(draft = applyMention(draft, action.user.pseudo), mentionSuggestions = emptyList())
        ChapterCommentsAction.OpenGifPicker -> copy(gifPickerOpen = true)
        ChapterCommentsAction.CloseGifPicker -> copy(gifPickerOpen = false)
        is ChapterCommentsAction.AttachGif -> copy(attachedGif = action.gif, gifPickerOpen = false)
        ChapterCommentsAction.RemoveGif -> copy(attachedGif = null)
    }

/** The composer opened on [target] with [draft], clear of the previous attempt. */
internal fun ChapterCommentsUiState.withComposerOpen(target: ComposerTarget, draft: String) = copy(
    composerOpen = true,
    target = target,
    draft = draft,
    sendError = null,
    mentionSuggestions = emptyList(),
    attachedGif = null,
)

internal fun ChapterCommentsUiState.withComposerClosed() = copy(
    composerOpen = false,
    target = ComposerTarget.NewThread,
    draft = "",
    sendError = null,
    mentionSuggestions = emptyList(),
    gifPickerOpen = false,
    attachedGif = null,
)

/** The state once [created] is published: the composer closes and the message joins the list in place. */
internal fun ChapterCommentsUiState.withPublished(created: ChapterCommentResponse, rootId: Long?) =
    withComposerClosed().copy(isSending = false, threads = threads.withCreated(created, rootId), total = total + 1)

/** The state once [updated] is saved: the composer closes and the message is replaced in place. */
internal fun ChapterCommentsUiState.withEdited(updated: ChapterCommentResponse, rootId: Long?) =
    withComposerClosed().copy(isSending = false, threads = threads.withReplaced(updated, rootId))

/** The state once the message [commentId] is deleted on the server. */
internal fun ChapterCommentsUiState.withDeleted(commentId: Long, rootId: Long?) = copy(
    threads = threads.withoutComment(commentId, rootId),
    total = (total - threads.messagesRemovedBy(commentId, rootId)).coerceAtLeast(0),
)
