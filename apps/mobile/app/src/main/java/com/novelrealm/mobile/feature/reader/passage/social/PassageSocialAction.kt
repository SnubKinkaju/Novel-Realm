package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.UserSearchResponse

sealed interface PassageSocialAction {
    /** The server decides between adding and removing the emoji; the rain plays only when it is added. */
    data class ReactToBlock(val blockIndex: Int, val emoji: String) : PassageSocialAction

    data object ReactionErrorShown : PassageSocialAction

    data object CelebrationShown : PassageSocialAction

    data class OpenThread(val blockIndex: Int) : PassageSocialAction

    data object CloseThread : PassageSocialAction

    /** Quotes the passage of the open thread, which the reader screen hands to the quote panel. */
    data object QuoteThreadBlock : PassageSocialAction

    data object Send : PassageSocialAction

    data class Delete(val comment: PassageCommentResponse) : PassageSocialAction

    data class ReactToComment(val annotationId: Long, val emoji: String) : PassageSocialAction

    data class VoteComment(val annotationId: Long, val value: Int) : PassageSocialAction

    data class OpenUser(val userId: Long) : PassageSocialAction

    /** What the composer of the open thread does with its draft: none of it reaches the server before [Send]. */
    sealed interface Draft : PassageSocialAction

    data class ChangeDraft(val draft: String) : Draft

    /** Types an `@` at the end of the draft, behind a space, to start a mention from its button. */
    data object InsertMentionTrigger : Draft

    data object ToggleSpoiler : Draft

    data class PickMention(val user: UserSearchResponse) : Draft

    /**
     * Targets [comment], which may be a reply: the server attaches the answer to the root of the thread. Answering
     * someone else on an empty draft mentions them, since only the author of the root would be notified otherwise.
     */
    data class StartReply(val comment: PassageCommentResponse) : Draft

    data object CancelReply : Draft

    data object OpenGifPicker : Draft

    data object CloseGifPicker : Draft

    data class AttachGif(val gif: GifResponse) : Draft

    data object RemoveGif : Draft
}
