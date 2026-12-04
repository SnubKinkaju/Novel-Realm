package com.novelrealm.mobile.feature.reader.passage.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.CreatePassageCommentRequest
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.live.ChapterLiveRepository
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.reader.comment.discussion.MentionAutocomplete
import com.novelrealm.mobile.feature.reader.live.ANY_BLOCK
import com.novelrealm.mobile.feature.reader.live.followDiscussion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The reactions and comments attached to the passages of the open chapter, and the composer of the open thread.
 *
 * The counts of every block arrive in one request when the chapter opens; a thread is requested only when the reader
 * unfolds it. There is no optimistic update: guessing locally would replay the rules of the server, such as touching
 * the same emoji again removing it, and a disagreement would make the emoji blink under the finger. What other readers
 * change arrives live while the chapter is shown.
 */
class PassageSocialViewModel(
    private val chapterId: Long,
    private val passageRepository: PassageRepository,
    private val userRepository: UserRepository,
    gifRepository: GifRepository,
    chapterLiveRepository: ChapterLiveRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(PassageSocialUiState())
    val uiState: StateFlow<PassageSocialUiState> = mutableUiState.asStateFlow()

    private val mentions = MentionAutocomplete(userRepository, viewModelScope) { suggestions ->
        mutableUiState.update { it.copy(mentionSuggestions = suggestions) }
    }

    init {
        if (chapterId > 0) {
            loadActivity()
            viewModelScope.followDiscussion(
                changes = chapterLiveRepository.changes(chapterId),
                kind = SourceKind.PASSAGE_COMMENT,
                watchers = mutableUiState.subscriptionCount,
                onChanged = ::refreshPassages,
            )
        }

        viewModelScope.launch {
            val available = gifRepository.isAvailable()
            mutableUiState.update { it.copy(gifAvailable = available) }
        }

        // Without the reader's profile the composer shows the initial of the pseudo: a failure is not worth reporting.
        viewModelScope.launch {
            userRepository.getMe().dataOrNull()?.let { me ->
                mutableUiState.update { it.copy(myAvatarUrl = me.avatarUrl, myPseudo = me.pseudo) }
            }
        }
    }

    fun onAction(action: PassageSocialAction) {
        when (action) {
            is PassageSocialAction.ReactToBlock -> reactToBlock(action.blockIndex, action.emoji)
            PassageSocialAction.ReactionErrorShown -> mutableUiState.update { it.copy(reactionError = null) }
            PassageSocialAction.CelebrationShown -> mutableUiState.update { it.copy(celebration = null) }
            is PassageSocialAction.OpenThread -> openThread(action.blockIndex)
            PassageSocialAction.CloseThread -> closeThread()
            PassageSocialAction.Send -> send()
            is PassageSocialAction.Delete -> delete(action.comment)
            is PassageSocialAction.ReactToComment -> act(
                call = { passageRepository.reactToComment(action.annotationId, action.emoji) },
                onSuccess = { state, reactions -> state.copy(thread = state.thread.withReactions(reactions)) },
            )
            is PassageSocialAction.VoteComment -> act(
                call = { passageRepository.voteComment(action.annotationId, action.value) },
                onSuccess = { state, votes -> state.copy(thread = state.thread.withVotes(votes)) },
            )
            is PassageSocialAction.Draft -> editDraft(action)
            PassageSocialAction.QuoteThreadBlock, is PassageSocialAction.OpenUser -> Unit
        }
    }

    private fun editDraft(action: PassageSocialAction.Draft) {
        when (action) {
            is PassageSocialAction.PickMention -> mentions.remember(action.user.id, action.user.pseudo)
            is PassageSocialAction.StartReply ->
                mutableUiState.value.replyMention(action.comment)?.let { mentions.remember(it.id, it.pseudo) }
            else -> Unit
        }

        mutableUiState.update { it.afterDraft(action) }

        if (action is PassageSocialAction.ChangeDraft || action == PassageSocialAction.InsertMentionTrigger) {
            // A lone `@` offers the people of the open thread without a request, as the discussion of the chapter does.
            mentions.suggest(mutableUiState.value.draft) { mutableUiState.value.thread.participants() }
        }
    }

    /** A failure stays silent: the reader is here to read, and missing marks under the text prevent nothing. */
    private fun loadActivity() {
        viewModelScope.launch {
            passageRepository.activity(chapterId).dataOrNull()?.let { chapterActivity ->
                mutableUiState.update {
                    it.copy(
                        activity = chapterActivity.blocks.associateBy { block -> block.blockIndex },
                        orphanedComments = chapterActivity.orphanedComments,
                    )
                }
            }
        }
    }

    /** The marks of every block come in one request; the open thread is refetched only when its block changed. */
    private fun refreshPassages(blocks: Set<Int?>) {
        val openBlock = mutableUiState.value.threadBlock

        loadActivity()

        if (openBlock != null && (ANY_BLOCK in blocks || openBlock in blocks)) refreshThread(openBlock)
    }

    private fun reactToBlock(blockIndex: Int, emoji: String) {
        viewModelScope.launch {
            when (val result = passageRepository.react(chapterId, blockIndex, emoji)) {
                is ApiResult.Success -> mutableUiState.update { current ->
                    val added = current.activity.isReactionAdded(blockIndex, emoji, result.data)

                    current.copy(
                        activity = current.activity.withReaction(blockIndex, result.data),
                        celebration = if (added) emoji else current.celebration,
                    )
                }

                is ApiResult.Error -> mutableUiState.update { it.copy(reactionError = result.userMessage()) }
            }
        }
    }

    private fun openThread(blockIndex: Int) {
        mutableUiState.update {
            it.copy(threadBlock = blockIndex, thread = emptyList(), threadLoading = true, error = null)
        }

        viewModelScope.launch {
            when (val result = passageRepository.thread(chapterId, blockIndex)) {
                is ApiResult.Success -> mutableUiState.update { it.copy(threadLoading = false, thread = result.data) }
                is ApiResult.Error -> mutableUiState.update {
                    it.copy(threadLoading = false, error = result.userMessage())
                }
            }
        }
    }

    /** The draft goes with the thread, and so does a running search, whose answer would refill the suggestions. */
    private fun closeThread() {
        mentions.forget()
        mentions.cancelSearch()
        mutableUiState.update { it.withThreadClosed() }
    }

    private fun send() {
        val current = mutableUiState.value
        val blockIndex = current.threadBlock ?: return

        if (!current.canSend) return

        val body = current.draft.trim()
        val mentionedUserIds = mentions.mentionedUserIds(body)
        mutableUiState.update { it.copy(isSending = true, error = null) }

        viewModelScope.launch {
            val result = passageRepository.comment(
                chapterId = chapterId,
                request = CreatePassageCommentRequest(
                    blockIndex = blockIndex,
                    body = body,
                    spoiler = current.spoiler,
                    parentId = current.replyTo?.id,
                    mentionedUserIds = mentionedUserIds,
                    gifUrl = current.attachedGif?.url,
                    gifPreviewUrl = current.attachedGif?.previewUrl,
                ),
            )

            when (result) {
                is ApiResult.Success -> {
                    mentions.forget()
                    mentions.cancelSearch()
                    mutableUiState.update { it.withCommentSent(blockIndex) }
                    // Placing a reply locally would replay the server's rule that attaches a reply to its root.
                    refreshThread(blockIndex)
                }

                is ApiResult.Error -> mutableUiState.update { it.copy(isSending = false, error = result.userMessage()) }
            }
        }
    }

    private fun delete(comment: PassageCommentResponse) {
        val blockIndex = mutableUiState.value.threadBlock ?: return

        viewModelScope.launch {
            when (val result = passageRepository.delete(comment.id)) {
                is ApiResult.Success -> {
                    // Deleting a root deletes its replies on the server too.
                    val removed = 1 + comment.replies.size
                    mutableUiState.update {
                        it.copy(activity = it.activity.withCommentCountChange(blockIndex, change = -removed))
                    }

                    refreshThread(blockIndex)
                }

                is ApiResult.Error -> mutableUiState.update { it.copy(error = result.userMessage()) }
            }
        }
    }

    /** An action in the open thread: its failure shows in the sheet, its success is applied by [onSuccess]. */
    private fun <T> act(
        call: suspend () -> ApiResult<T>,
        onSuccess: (PassageSocialUiState, T) -> PassageSocialUiState,
    ) {
        viewModelScope.launch {
            when (val result = call()) {
                is ApiResult.Success -> mutableUiState.update { onSuccess(it, result.data) }
                is ApiResult.Error -> mutableUiState.update { it.copy(error = result.userMessage()) }
            }
        }
    }

    /** Reloads the thread without emptying it first, so that the correction does not blink. */
    private fun refreshThread(blockIndex: Int) {
        viewModelScope.launch {
            passageRepository.thread(chapterId, blockIndex).dataOrNull()?.let { thread ->
                mutableUiState.update { it.copy(thread = thread) }
            }
        }
    }

    companion object {
        fun factory(chapterId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                PassageSocialViewModel(
                    chapterId = chapterId,
                    passageRepository = container.passageRepository,
                    userRepository = container.userRepository,
                    gifRepository = container.gifRepository,
                    chapterLiveRepository = container.chapterLiveRepository,
                )
            }
        }
    }
}
