package com.novelrealm.mobile.ui.reader.passage.social

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.data.remote.dto.passage.BlockActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.repository.passage.PassageRepository

data class PassageSocialUiState(
    /** Keyed by the block's current index, which the server re-anchors after a re-ingestion of the chapter. */
    val activity: Map<Int, BlockActivityDto> = emptyMap(),
    /** Comments whose passage left the chapter: they are reported at the end of the chapter. */
    val orphanedComments: Long = 0,
    val threadBlock: Int? = null,
    val thread: List<PassageCommentDto> = emptyList(),
    val threadLoading: Boolean = false,
    val draft: String = "",
    val spoiler: Boolean = false,
    val isSending: Boolean = false,
    val replyTo: PassageCommentDto? = null,
    /** The emoji whose rain plays once: the screen resets it, or every recomposition would replay the rain. */
    val celebration: String? = null,
    /** The error of an action in the thread sheet, which shows it: it never clears what is already shown. */
    val error: String? = null,
    /** The error of a reaction to a block, made on the page and shown there, the thread sheet being closed. */
    val reactionError: String? = null,
    val mentionSuggestions: List<UserSearchDto> = emptyList(),
    val gifAvailable: Boolean = false,
    val gifPickerOpen: Boolean = false,
    val attachedGif: GifDto? = null,
    /** The signed-in reader shown at the head of the composer; `null` until `getMe()` answers. */
    val myAvatarUrl: String? = null,
    val myPseudo: String? = null,
) {
    val canSend: Boolean
        get() = !isSending && hasContent && draft.length <= PassageRepository.MAX_BODY_LENGTH

    private val hasContent: Boolean
        get() = draft.isNotBlank() || attachedGif != null
}

/** The state once the thread is closed: the draft, its reply target, its mentions and its GIF go with it. */
internal fun PassageSocialUiState.withThreadClosed(): PassageSocialUiState = withDraftCleared().copy(
    threadBlock = null,
    thread = emptyList(),
)

/** The state once a comment is posted on [blockIndex]: the draft is emptied and the block counts one more comment. */
internal fun PassageSocialUiState.withCommentSent(blockIndex: Int): PassageSocialUiState = withDraftCleared().copy(
    isSending = false,
    activity = activity.withCommentCountChange(blockIndex, change = 1),
)

private fun PassageSocialUiState.withDraftCleared(): PassageSocialUiState = copy(
    draft = "",
    spoiler = false,
    replyTo = null,
    mentionSuggestions = emptyList(),
    gifPickerOpen = false,
    attachedGif = null,
)
