package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.BlockActivityResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.PassageReactionResponse
import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.ui.mention.applyMention

private const val MENTION_TRIGGER = "@"

data class PassageSocialUiState(
    /** Keyed by the block's current index, which the server re-anchors after a re-ingestion of the chapter. */
    val activity: Map<Int, BlockActivityResponse> = emptyMap(),
    /** Comments whose passage left the chapter: they are reported at the end of the chapter. */
    val orphanedComments: Long = 0,
    val threadBlock: Int? = null,
    val thread: List<PassageCommentResponse> = emptyList(),
    val threadLoading: Boolean = false,
    val draft: String = "",
    val spoiler: Boolean = false,
    val isSending: Boolean = false,
    val replyTo: PassageCommentResponse? = null,
    /** The emoji whose rain plays once: the screen resets it, or every recomposition would replay the rain. */
    val celebration: String? = null,
    /** The error of an action in the thread sheet, which shows it: it never clears what is already shown. */
    val error: String? = null,
    /** The error of a reaction to a block, made on the page and shown there, the thread sheet being closed. */
    val reactionError: String? = null,
    val mentionSuggestions: List<UserSearchResponse> = emptyList(),
    val gifAvailable: Boolean = false,
    val gifPickerOpen: Boolean = false,
    val attachedGif: GifResponse? = null,
    /** The signed-in reader shown at the head of the composer; `null` until `getMe()` answers. */
    val myAvatarUrl: String? = null,
    val myPseudo: String? = null,
) {
    val canSend: Boolean
        get() = !isSending && hasContent && draft.length <= PassageRepository.MAX_BODY_LENGTH

    private val hasContent: Boolean
        get() = draft.isNotBlank() || attachedGif != null
}

/** The state once the composer did [action] to its draft. */
internal fun PassageSocialUiState.afterDraft(action: PassageSocialAction.Draft): PassageSocialUiState = when (action) {
    is PassageSocialAction.ChangeDraft -> copy(draft = action.draft)
    PassageSocialAction.InsertMentionTrigger -> copy(draft = draft.withMentionTrigger())
    PassageSocialAction.ToggleSpoiler -> copy(spoiler = !spoiler)
    is PassageSocialAction.PickMention ->
        copy(draft = applyMention(draft, action.user.pseudo), mentionSuggestions = emptyList())
    is PassageSocialAction.StartReply -> copy(
        replyTo = action.comment,
        draft = replyMention(action.comment)?.let { "$MENTION_TRIGGER${it.pseudo} " } ?: draft,
        error = null,
    )
    PassageSocialAction.CancelReply -> copy(replyTo = null)
    PassageSocialAction.OpenGifPicker -> copy(gifPickerOpen = true)
    PassageSocialAction.CloseGifPicker -> copy(gifPickerOpen = false)
    is PassageSocialAction.AttachGif -> copy(attachedGif = action.gif, gifPickerOpen = false)
    PassageSocialAction.RemoveGif -> copy(attachedGif = null)
}

/** The author a reply to [comment] mentions: only on an empty draft, which the mention then opens. */
internal fun PassageSocialUiState.replyMention(comment: PassageCommentResponse): UserSearchResponse? =
    comment.asMentionCandidate()?.takeIf { draft.isEmpty() }

private fun String.withMentionTrigger(): String {
    val needsSpace = isNotEmpty() && !endsWith(" ") && !endsWith("\n")

    return this + if (needsSpace) " $MENTION_TRIGGER" else MENTION_TRIGGER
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

/** Whether [reaction], the server's answer to a tap on [emoji] over [blockIndex], adds the emoji to the block. */
internal fun Map<Int, BlockActivityResponse>.isReactionAdded(
    blockIndex: Int,
    emoji: String,
    reaction: PassageReactionResponse,
): Boolean {
    val hadBefore = this[blockIndex]?.myReactions?.contains(emoji) == true

    return !hadBefore && emoji in reaction.myReactions
}

internal fun Map<Int, BlockActivityResponse>.withReaction(
    blockIndex: Int,
    reaction: PassageReactionResponse,
): Map<Int, BlockActivityResponse> {
    val block = blockOrEmpty(blockIndex).copy(reactions = reaction.reactions, myReactions = reaction.myReactions)

    return withBlock(block)
}

/**
 * The activity once [change] comments were added to or removed from [blockIndex], rather than asking the server for
 * the counts of the whole chapter again for one comment.
 */
internal fun Map<Int, BlockActivityResponse>.withCommentCountChange(
    blockIndex: Int,
    change: Int,
): Map<Int, BlockActivityResponse> {
    val previous = blockOrEmpty(blockIndex)
    val count = (previous.commentCount + change).coerceAtLeast(0)

    return withBlock(previous.copy(commentCount = count))
}

private fun Map<Int, BlockActivityResponse>.blockOrEmpty(blockIndex: Int): BlockActivityResponse =
    this[blockIndex]?.copy(blockIndex = blockIndex)
        ?: BlockActivityResponse(blockIndex, commentCount = 0, myReactions = emptyList(), reactions = emptyList())

/** A block with neither reaction nor comment leaves the map, so that no empty mark is drawn under it. */
private fun Map<Int, BlockActivityResponse>.withBlock(
    block: BlockActivityResponse,
): Map<Int, BlockActivityResponse> =
    if (block.reactions.isEmpty() && block.commentCount == 0L) {
        this - block.blockIndex
    } else {
        this + (block.blockIndex to block)
    }
