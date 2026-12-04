package com.novelrealm.mobile.ui.reader.comment.discussion

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.ui.mention.applyMention
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

private const val MAX_PARTICIPANT_SUGGESTIONS = 8

/**
 * The composer of the chapter discussion, owned by [ChapterCommentsViewModel]: what it targets, its draft, its
 * mentions and its GIF. Sending belongs to the ViewModel, since it changes the threads.
 */
class CommentComposerController internal constructor(
    private val state: MutableStateFlow<ChapterCommentsUiState>,
    private val mentions: MentionAutocomplete,
) {

    fun setDraft(draft: String) {
        state.update { it.copy(draft = draft, sendError = null) }
        mentions.suggest(draft) { state.value.threads.participants(MAX_PARTICIPANT_SUGGESTIONS) }
    }

    fun startNewThread() {
        mentions.forget()
        state.update { it.withComposerOpen(ComposerTarget.NewThread, draft = "") }
    }

    /**
     * Prepares a reply in the thread of [rootId]. With [mention], the pseudo aimed at opens the draft as a real
     * mention, so that the person aimed at is notified as well as the author of the thread.
     */
    fun startReply(rootId: Long, toUserId: Long?, toPseudo: String?, mention: Boolean) {
        val mentionedPseudo = toPseudo?.takeIf { mention && it.isNotBlank() }

        mentions.forget()
        if (mentionedPseudo != null && toUserId != null) mentions.remember(toUserId, mentionedPseudo)

        val draft = mentionedPseudo?.let { "@$it " }.orEmpty()
        state.update { it.withComposerOpen(ComposerTarget.Reply(rootId, toPseudo), draft) }
    }

    fun startEdit(comment: ChapterCommentDto, rootId: Long?) {
        mentions.forget()
        state.update { it.withComposerOpen(ComposerTarget.Edit(comment, rootId), comment.body.orEmpty()) }
    }

    fun closeComposer() {
        mentions.forget()
        mentions.cancelSearch()
        state.update { it.withComposerClosed() }
    }

    /** Puts the chosen pseudo in place of the `@` being typed, and remembers whom it designates. */
    fun pickMention(user: UserSearchDto) {
        mentions.remember(user.id, user.pseudo)
        state.update { it.copy(draft = applyMention(it.draft, user.pseudo), mentionSuggestions = emptyList()) }
    }

    fun openGifPicker() = state.update { it.copy(gifPickerOpen = true) }

    fun closeGifPicker() = state.update { it.copy(gifPickerOpen = false) }

    fun attachGif(gif: GifDto) = state.update { it.copy(attachedGif = gif, gifPickerOpen = false) }

    fun removeGif() = state.update { it.copy(attachedGif = null) }
}
