package com.novelrealm.mobile.ui.reader.passage.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.passage.CreatePassageCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import com.novelrealm.mobile.data.repository.passage.PassageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The reactions and comments attached to the passages of the open chapter.
 *
 * The counts of every block arrive in one request when the chapter opens; a thread is requested only when the reader
 * unfolds it. There is no optimistic update: guessing locally would replay the rules of the server, such as touching
 * the same emoji again removing it, and a disagreement would make the emoji blink under the finger.
 */
class PassageSocialViewModel(
    private val chapterId: Long,
    private val passageRepository: PassageRepository,
    userRepository: UserRepository,
    gifRepository: GifRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(PassageSocialUiState())
    val state: StateFlow<PassageSocialUiState> = mutableState.asStateFlow()

    val draftEditor = PassageDraftEditor(mutableState, viewModelScope, userRepository)
    val gifAttachment = PassageGifAttachment(mutableState, viewModelScope, gifRepository)

    init {
        if (chapterId > 0) loadActivity()
    }

    /** A failure stays silent: the reader is here to read, and missing marks under the text prevent nothing. */
    private fun loadActivity() {
        viewModelScope.launch {
            passageRepository.activity(chapterId).dataOrNull()?.let { chapterActivity ->
                mutableState.update {
                    it.copy(
                        activity = chapterActivity.blocks.associateBy { block -> block.blockIndex },
                        orphanedComments = chapterActivity.orphanedComments,
                    )
                }
            }
        }
    }

    /** The server decides between adding and removing the emoji; the rain plays only when it is added. */
    fun reactToBlock(blockIndex: Int, emoji: String) {
        viewModelScope.launch {
            when (val result = passageRepository.react(chapterId, blockIndex, emoji)) {
                is ApiResult.Success -> mutableState.update { current ->
                    val added = current.activity.isReactionAdded(blockIndex, emoji, result.data)

                    current.copy(
                        activity = current.activity.withReaction(blockIndex, result.data),
                        celebration = if (added) emoji else current.celebration,
                    )
                }

                is ApiResult.Error -> mutableState.update { it.copy(reactionError = result.userMessage()) }
            }
        }
    }

    fun reactionErrorShown() = mutableState.update { it.copy(reactionError = null) }

    fun celebrationShown() = mutableState.update { it.copy(celebration = null) }

    fun openThread(blockIndex: Int) {
        mutableState.update {
            it.copy(threadBlock = blockIndex, thread = emptyList(), threadLoading = true, error = null)
        }

        viewModelScope.launch {
            when (val result = passageRepository.thread(chapterId, blockIndex)) {
                is ApiResult.Success -> mutableState.update { it.copy(threadLoading = false, thread = result.data) }
                is ApiResult.Error -> mutableState.update {
                    it.copy(threadLoading = false, error = result.userMessage())
                }
            }
        }
    }

    fun closeThread() {
        draftEditor.discard()
        mutableState.update { it.withThreadClosed() }
    }

    fun send() {
        val current = mutableState.value
        val blockIndex = current.threadBlock ?: return
        if (!current.canSend) return

        val body = current.draft.trim()
        val mentionedUserIds = draftEditor.mentionedUserIds(body)
        mutableState.update { it.copy(isSending = true, error = null) }

        viewModelScope.launch {
            val result = passageRepository.comment(
                chapterId = chapterId,
                request = CreatePassageCommentRequestDto(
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
                    draftEditor.discard()
                    mutableState.update { it.withCommentSent(blockIndex) }
                    // Placing a reply locally would replay the server's rule that attaches a reply to its root.
                    refreshThread(blockIndex)
                }

                is ApiResult.Error -> mutableState.update { it.copy(isSending = false, error = result.userMessage()) }
            }
        }
    }

    fun delete(comment: PassageCommentDto) {
        val blockIndex = mutableState.value.threadBlock ?: return

        viewModelScope.launch {
            when (val result = passageRepository.delete(comment.id)) {
                is ApiResult.Success -> {
                    // Deleting a root deletes its replies on the server too.
                    val removed = 1 + comment.replies.size
                    mutableState.update {
                        it.copy(activity = it.activity.withCommentCountChange(blockIndex, change = -removed))
                    }
                    refreshThread(blockIndex)
                }

                is ApiResult.Error -> mutableState.update { it.copy(error = result.userMessage()) }
            }
        }
    }

    fun reactToComment(annotationId: Long, emoji: String) {
        viewModelScope.launch {
            when (val result = passageRepository.reactToComment(annotationId, emoji)) {
                is ApiResult.Success -> mutableState.update { it.copy(thread = it.thread.withReactions(result.data)) }
                is ApiResult.Error -> mutableState.update { it.copy(error = result.userMessage()) }
            }
        }
    }

    fun voteComment(annotationId: Long, value: Int) {
        viewModelScope.launch {
            when (val result = passageRepository.voteComment(annotationId, value)) {
                is ApiResult.Success -> mutableState.update { it.copy(thread = it.thread.withVotes(result.data)) }
                is ApiResult.Error -> mutableState.update { it.copy(error = result.userMessage()) }
            }
        }
    }

    /** Reloads the thread without emptying it first, so that the correction does not blink. */
    private fun refreshThread(blockIndex: Int) {
        viewModelScope.launch {
            passageRepository.thread(chapterId, blockIndex).dataOrNull()?.let { thread ->
                mutableState.update { it.copy(thread = thread) }
            }
        }
    }
}
