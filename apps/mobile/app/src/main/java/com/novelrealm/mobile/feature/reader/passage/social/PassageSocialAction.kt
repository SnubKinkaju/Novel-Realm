package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.MentionSuggestionResponse
import com.novelrealm.client.model.PassageCommentResponse

sealed interface PassageSocialAction {
    /** The server decides between adding and removing the emoji; the rain plays only when it is added. */
    data class ReactToBlock(val blockIndex: Int, val emoji: String) : PassageSocialAction

    sealed interface Notice : PassageSocialAction

    data object ReactionErrorShown : Notice

    data object CelebrationShown : Notice

    /** Opens the thread of a passage, with [highlight] a comment to bring into view and highlight. */
    data class OpenThread(val blockIndex: Int, val highlight: Long? = null) : PassageSocialAction

    data object CloseThread : PassageSocialAction

    data object HighlightShown : Notice

    /** Quotes the passage of the open thread, which the reader screen hands to the quote panel. */
    data object QuoteThreadBlock : PassageSocialAction

    data class FinishRemoval(val noticeId: String, val undo: Boolean) : PassageSocialAction

    data object ShowArrivals : Notice

    data object Send : PassageSocialAction

    data class Delete(val comment: PassageCommentResponse) : PassageSocialAction

    data class ReactToComment(val annotationId: Long, val emoji: String) : PassageSocialAction

    data class VoteComment(val annotationId: Long, val value: Int) : PassageSocialAction

    data class OpenUser(val userId: Long) : PassageSocialAction

    data class Seen(val commentId: Long) : PassageSocialAction

    /** Adds the GIF of a comment to the reader's favourites, or takes it out; a refusal undoes it. */
    data class ToggleGifFavorite(val gif: GifResponse) : PassageSocialAction

    /** What the composer of the open thread does with its draft: none of it reaches the server before [Send]. */
    sealed interface Draft : PassageSocialAction

    data class ChangeDraft(val draft: String, val caret: Int = draft.length) : Draft

    /** Types an `@` at the end of the draft, behind a space, to start a mention from its button. */
    data object InsertMentionTrigger : Draft

    data class SetEditing(val active: Boolean) : Draft

    data object ToggleSpoiler : Draft

    data class PickMention(val user: MentionSuggestionResponse) : Draft

    data object DismissMentions : Draft

    /**
     * Targets [comment], which may be a reply: the server attaches the answer to the root of the thread. Answering
     * someone else on an empty draft mentions them, since only the author of the root would be notified otherwise.
     */
    data class StartReply(val comment: PassageCommentResponse) : Draft

    data object CancelReply : Draft

    sealed interface Attachment : Draft

    data object OpenGifPicker : Attachment

    data object CloseGifPicker : Attachment

    data class AttachGif(val gif: GifResponse) : Attachment

    data object RemoveGif : Attachment
}
