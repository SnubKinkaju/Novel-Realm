package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.CreatePassageCommentRequest
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.feature.reader.comment.discussion.MentionAutocomplete
import kotlinx.coroutines.flow.StateFlow

internal data class PassageDraft(val text: String, val caret: Int, val gif: GifResponse?, val spoiler: Boolean,
    val reply: PassageCommentResponse?, val mentions: Map<Long, String>, val error: UiText?) {
    fun restore(state: PassageSocialUiState) = state.copy(draft = text, caret = caret, attachedGif = gif,
        spoiler = spoiler, replyTo = reply, error = error, editing = error != null)

    companion object {
        fun capture(state: PassageSocialUiState, mentions: Map<Long, String>) =
            PassageDraft(state.draft, state.caret, state.attachedGif, state.spoiler, state.replyTo,
                mentions, state.error)
    }
}

internal fun PassageSocialUiState.commentRequest(block: Int, mentioned: List<Long>) = CreatePassageCommentRequest(
    blockIndex = block, body = draft.trim(), spoiler = spoiler, parentId = replyTo?.id, mentionedUserIds = mentioned,
    gifUrl = attachedGif?.url, gifPreviewUrl = attachedGif?.previewUrl,
    gifId = attachedGif?.id?.takeIf { it.isNotBlank() }, gifWidth = attachedGif?.width, gifHeight = attachedGif?.height,
)

internal fun PassageSocialUiState.afterPost(block: Int, created: PassageCommentResponse,
    parent: Long?): PassageSocialUiState {
    if (draftBlock != block) return copy(activity = activity.withCommentCountChange(block, 1))

    val sent = withCommentSent(block, created.id)

    return if (threadBlock == block) sent.copy(thread = thread.withPost(created, parent))
    else sent.copy(highlightedCommentId = null)
}

internal class PassageDrafts(private val state: StateFlow<PassageSocialUiState>,
    private val mentions: MentionAutocomplete,
    private val update: ((PassageSocialUiState) -> PassageSocialUiState) -> Unit) {
    private val drafts = mutableMapOf<Int, PassageDraft>()

    fun edit(action: PassageSocialAction.Draft) {
        if (state.value.isSending) return

        when (action) {
            is PassageSocialAction.PickMention -> {
                mentions.remember(action.user.id, action.user.pseudo)
                mentions.cancelSearch()
            }
            PassageSocialAction.DismissMentions ->
                mentions.dismiss(state.value.draft, state.value.caret)
            is PassageSocialAction.StartReply ->
                state.value.replyMention(action.comment)?.let { mentions.remember(it.id, it.pseudo) }
            else -> Unit
        }

        update { it.afterDraft(action) }

        if (action is PassageSocialAction.ChangeDraft || action == PassageSocialAction.InsertMentionTrigger) {
            mentions.suggest(state.value.draft, state.value.caret)
        }
    }

    fun open(blockIndex: Int, sending: Boolean) {
        val previous = state.value
        val saved = drafts.remove(blockIndex)

        if (previous.draftBlock != blockIndex) {
            previous.draftBlock?.let { block ->
                if (previous.draft.isNotEmpty() || previous.attachedGif != null || previous.replyTo != null) {
                    drafts[block] = PassageDraft.capture(previous, mentions.pickedMentions)
                }
            }

            mentions.restore(saved?.mentions.orEmpty())
        }

        update {
            val opened = it.withThreadOpened(blockIndex).copy(isSending = sending)
            saved?.restore(opened) ?: opened
        }
    }

    fun finishSend(result: ApiResult<PassageCommentResponse>, block: Int, parent: Long?) {
        val current = state.value.draftBlock == block

        when (result) {
            is ApiResult.Success -> {
                drafts.remove(block)

                if (current) mentions.forget()
                update { it.afterPost(block, result.data, parent) }
            }
            is ApiResult.Error -> {
                val message = result.toUiText()

                if (current) update { it.copy(isSending = false, editing = true, error = message) }
                else drafts[block]?.let { drafts[block] = it.copy(error = message) }
            }
        }
    }
}
