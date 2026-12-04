package com.novelrealm.mobile.ui.reader.comment.discussion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.CreateCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How many threads the chapter shows at first, and at each "see more". */
internal const val COMMENT_PAGE_SIZE = 6

/**
 * The discussion of a chapter, shown in the flow of the chapter itself. Mutations update the threads locally, with
 * the rules of the server, rather than reloading them: a reload would send the reader back to the top of the page
 * right after replying.
 */
class ChapterCommentsViewModel(
    private val chapterId: Long,
    private val commentRepository: CommentRepository,
    userRepository: UserRepository,
    gifRepository: GifRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ChapterCommentsUiState())
    val state: StateFlow<ChapterCommentsUiState> = mutableState.asStateFlow()

    private val mentions = MentionAutocomplete(userRepository, viewModelScope) { suggestions ->
        mutableState.update { it.copy(mentionSuggestions = suggestions) }
    }
    val composer = CommentComposerController(mutableState, mentions)

    private var nextPage = 0

    init {
        // The reader creates this ViewModel before it knows its chapter: the id is then 0, and there is nothing to ask.
        if (chapterId > 0) load() else mutableState.update { it.copy(isLoading = false) }

        viewModelScope.launch {
            val available = gifRepository.isAvailable()
            mutableState.update { it.copy(gifAvailable = available) }
        }
    }

    fun load() {
        mutableState.update { it.copy(isLoading = true, error = null, endReached = false) }
        nextPage = 0

        viewModelScope.launch {
            when (val result = commentRepository.getComments(chapterId, page = 0, size = COMMENT_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    mutableState.update {
                        it.copy(isLoading = false, threads = result.data.content, endReached = result.data.isLastPage)
                    }
                    refreshTotal()
                }

                is ApiResult.Error -> mutableState.update { it.copy(isLoading = false, error = result.userMessage()) }
            }
        }
    }

    /** Loads the next threads, on a button rather than on scroll: nobody wants a page end that grows by itself. */
    fun loadMore() {
        val current = mutableState.value
        if (current.isLoading || current.isLoadingMore || current.endReached) return

        mutableState.update { it.copy(isLoadingMore = true, actionError = null) }
        viewModelScope.launch {
            when (val result = commentRepository.getComments(chapterId, page = nextPage, size = COMMENT_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    mutableState.update {
                        it.copy(
                            isLoadingMore = false,
                            threads = it.threads.withNextPage(result.data.content),
                            endReached = result.data.isLastPage,
                        )
                    }
                }

                is ApiResult.Error -> mutableState.update {
                    it.copy(isLoadingMore = false, actionError = result.userMessage())
                }
            }
        }
    }

    fun send() {
        val current = mutableState.value
        if (!current.canSend) return

        val body = current.draft.trim()
        mutableState.update { it.copy(isSending = true, sendError = null) }

        viewModelScope.launch {
            when (val target = current.target) {
                is ComposerTarget.Edit -> saveEdit(target, body)
                is ComposerTarget.Reply -> publish(body, rootId = target.rootId, gif = current.attachedGif)
                ComposerTarget.NewThread -> publish(body, rootId = null, gif = current.attachedGif)
            }
        }
    }

    fun delete(comment: ChapterCommentDto, rootId: Long?) {
        mutableState.update { it.copy(actionError = null) }
        viewModelScope.launch {
            when (val result = commentRepository.delete(comment.id)) {
                is ApiResult.Success -> mutableState.update { it.withDeleted(comment.id, rootId) }
                is ApiResult.Error -> showActionError(result)
            }
        }
    }

    /** Sets or removes an emoji; the server decides which, and its answer is applied as it comes, without guessing. */
    fun react(commentId: Long, emoji: String) {
        mutableState.update { it.copy(actionError = null) }
        viewModelScope.launch {
            when (val result = commentRepository.react(commentId, emoji)) {
                is ApiResult.Success -> mutableState.update { it.copy(threads = it.threads.withReactions(result.data)) }
                is ApiResult.Error -> showActionError(result)
            }
        }
    }

    /** Sets, switches or removes a vote; the server decides which, and its answer is applied as it comes. */
    fun vote(commentId: Long, value: Int) {
        mutableState.update { it.copy(actionError = null) }
        viewModelScope.launch {
            when (val result = commentRepository.vote(commentId, value)) {
                is ApiResult.Success -> mutableState.update { it.copy(threads = it.threads.withVotes(result.data)) }
                is ApiResult.Error -> showActionError(result)
            }
        }
    }

    /** Publishes a new thread, or a reply in the thread of [rootId]. On failure the sheet stays open with its text. */
    private suspend fun publish(body: String, rootId: Long?, gif: GifDto?) {
        val result = commentRepository.create(
            chapterId = chapterId,
            request = CreateCommentRequestDto(
                body = body,
                parentId = rootId,
                mentionedUserIds = mentions.mentionedUserIds(body),
                gifUrl = gif?.url,
                gifPreviewUrl = gif?.previewUrl,
            ),
        )

        when (result) {
            is ApiResult.Success -> {
                mentions.forget()
                mentions.cancelSearch()
                mutableState.update { it.withPublished(result.data, rootId) }
            }

            is ApiResult.Error -> showSendError(result)
        }
    }

    private suspend fun saveEdit(target: ComposerTarget.Edit, body: String) {
        when (val result = commentRepository.update(target.comment.id, body)) {
            is ApiResult.Success -> mutableState.update { it.withEdited(result.data, target.rootId) }
            is ApiResult.Error -> showSendError(result)
        }
    }

    /** The total counts the replies too, which the loaded threads do not tell. */
    private fun refreshTotal() {
        viewModelScope.launch {
            val result = commentRepository.getCount(chapterId)
            if (result is ApiResult.Success) mutableState.update { it.copy(total = result.data) }
        }
    }

    private fun showActionError(error: ApiResult.Error) {
        mutableState.update { it.copy(actionError = error.userMessage()) }
    }

    private fun showSendError(error: ApiResult.Error) {
        mutableState.update { it.copy(isSending = false, sendError = error.userMessage()) }
    }
}
