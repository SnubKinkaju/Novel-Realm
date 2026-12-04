package com.novelrealm.mobile.feature.reader.comment.discussion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.CreateChapterCommentRequest
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.PageResponseChapterCommentResponse
import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.live.ChapterLiveRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.reader.live.followDiscussion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How many threads the chapter shows at first, and at each "see more". */
internal const val COMMENT_PAGE_SIZE = 6

private const val MAX_PARTICIPANT_SUGGESTIONS = 8

/**
 * The discussion of a chapter, shown in the flow of the chapter itself, and its composer. Mutations update the threads
 * locally, with the rules of the server, rather than reloading them: a reload would send the reader back to the top of
 * the page right after replying. The changes other readers make arrive live while the discussion is shown.
 */
class ChapterCommentsViewModel(
    private val chapterId: Long,
    private val commentRepository: CommentRepository,
    userRepository: UserRepository,
    gifRepository: GifRepository,
    chapterLiveRepository: ChapterLiveRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(ChapterCommentsUiState())
    val uiState: StateFlow<ChapterCommentsUiState> = mutableUiState.asStateFlow()

    private val mentions = MentionAutocomplete(userRepository, viewModelScope) { suggestions ->
        mutableUiState.update { it.copy(mentionSuggestions = suggestions) }
    }

    private var nextPage = 0

    init {
        // The reader asks for this ViewModel before it knows its chapter: the id is then 0, with nothing to ask.
        if (chapterId > 0) {
            load()
            viewModelScope.followDiscussion(
                changes = chapterLiveRepository.changes(chapterId),
                kind = SourceKind.CHAPTER_COMMENT,
                watchers = mutableUiState.subscriptionCount,
            ) { refreshShown() }
        } else {
            mutableUiState.update { it.copy(isLoading = false) }
        }

        viewModelScope.launch {
            val available = gifRepository.isAvailable()
            mutableUiState.update { it.copy(gifAvailable = available) }
        }
    }

    fun onAction(action: ChapterCommentsAction) {
        when (action) {
            ChapterCommentsAction.Retry -> load()
            ChapterCommentsAction.LoadMore -> loadMore()
            ChapterCommentsAction.Send -> send()
            is ChapterCommentsAction.Delete -> act(
                call = { commentRepository.delete(action.comment.id) },
                onSuccess = { state, _ -> state.withDeleted(action.comment.id, action.rootId) },
            )
            is ChapterCommentsAction.React -> act(
                call = { commentRepository.react(action.commentId, action.emoji) },
                onSuccess = { state, reactions -> state.copy(threads = state.threads.withReactions(reactions)) },
            )
            is ChapterCommentsAction.Vote -> act(
                call = { commentRepository.vote(action.commentId, action.value) },
                onSuccess = { state, votes -> state.copy(threads = state.threads.withVotes(votes)) },
            )
            is ChapterCommentsAction.Composer -> editComposer(action)
            is ChapterCommentsAction.OpenUser -> Unit
        }
    }

    private fun editComposer(action: ChapterCommentsAction.Composer) {
        mentions.follow(action)
        mutableUiState.update { it.afterComposer(action) }

        if (action is ChapterCommentsAction.ChangeDraft) {
            mentions.suggest(action.draft) { mutableUiState.value.threads.participants(MAX_PARTICIPANT_SUGGESTIONS) }
        }
    }

    private fun load() {
        mutableUiState.update { it.copy(isLoading = true, error = null, endReached = false) }
        nextPage = 0

        viewModelScope.launch {
            when (val result = commentRepository.getComments(chapterId, page = 0, size = COMMENT_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    mutableUiState.update {
                        it.copy(isLoading = false, threads = result.data.content, endReached = result.data.isLastPage)
                    }

                    refreshTotal()
                }

                is ApiResult.Error -> mutableUiState.update { it.copy(isLoading = false, error = result.userMessage()) }
            }
        }
    }

    private fun loadMore() {
        val current = mutableUiState.value

        if (current.isLoading || current.isLoadingMore || current.endReached) return

        mutableUiState.update { it.copy(isLoadingMore = true, actionError = null) }
        viewModelScope.launch {
            when (val result = commentRepository.getComments(chapterId, page = nextPage, size = COMMENT_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    mutableUiState.update {
                        it.copy(
                            isLoadingMore = false,
                            threads = it.threads.withNextPage(result.data.content),
                            endReached = result.data.isLastPage,
                        )
                    }
                }

                is ApiResult.Error -> mutableUiState.update {
                    it.copy(isLoadingMore = false, actionError = result.userMessage())
                }
            }
        }
    }

    private fun send() {
        val current = mutableUiState.value

        if (!current.canSend) return

        val body = current.draft.trim()
        mutableUiState.update { it.copy(isSending = true, sendError = null) }

        viewModelScope.launch {
            when (val target = current.target) {
                is ComposerTarget.Edit -> saveEdit(target, body)
                is ComposerTarget.Reply -> publish(body, rootId = target.rootId, gif = current.attachedGif)
                ComposerTarget.NewThread -> publish(body, rootId = null, gif = current.attachedGif)
            }
        }
    }

    /** An action on the list: its failure shows with the list, its success is applied by [onSuccess]. */
    private fun <T> act(
        call: suspend () -> ApiResult<T>,
        onSuccess: (ChapterCommentsUiState, T) -> ChapterCommentsUiState,
    ) {
        mutableUiState.update { it.copy(actionError = null) }
        viewModelScope.launch {
            when (val result = call()) {
                is ApiResult.Success -> mutableUiState.update { onSuccess(it, result.data) }
                is ApiResult.Error -> mutableUiState.update { it.copy(actionError = result.userMessage()) }
            }
        }
    }

    /** Publishes a new thread, or a reply in the thread of [rootId]. On failure the sheet stays open with its text. */
    private suspend fun publish(body: String, rootId: Long?, gif: GifResponse?) {
        val result = commentRepository.create(
            chapterId = chapterId,
            request = CreateChapterCommentRequest(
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
                mutableUiState.update { it.withPublished(result.data, rootId) }
            }

            is ApiResult.Error -> showSendError(result)
        }
    }

    private suspend fun saveEdit(target: ComposerTarget.Edit, body: String) {
        when (val result = commentRepository.update(target.comment.id, body)) {
            is ApiResult.Success -> mutableUiState.update { it.withEdited(result.data, target.rootId) }
            is ApiResult.Error -> showSendError(result)
        }
    }

    /**
     * Refetches the pages already shown, in place and without a spinner: a comment another reader posts then appears
     * without sending this one back to the first page.
     */
    private fun refreshShown() {
        val shownPages = nextPage
        val current = mutableUiState.value

        if (shownPages == 0 || current.isLoading || current.isLoadingMore) return

        viewModelScope.launch {
            val pages = (0 until shownPages).map { page ->
                commentRepository.getComments(chapterId, page, COMMENT_PAGE_SIZE).dataOrNull() ?: return@launch
            }

            // A "see more" that ended meanwhile added a page these do not hold: the next change refetches it too.
            if (nextPage != shownPages) return@launch

            mutableUiState.update {
                it.copy(
                    threads = pages.flatMap { page -> page.content }.distinctBy { thread -> thread.id },
                    endReached = pages.last().isLastPage,
                )
            }

            refreshTotal()
        }
    }

    /** The total counts the replies too, which the loaded threads do not tell. */
    private fun refreshTotal() {
        viewModelScope.launch {
            val result = commentRepository.getCount(chapterId)

            if (result is ApiResult.Success) mutableUiState.update { it.copy(total = result.data) }
        }
    }

    private fun showSendError(error: ApiResult.Error) {
        mutableUiState.update { it.copy(isSending = false, sendError = error.userMessage()) }
    }

    companion object {
        fun factory(chapterId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ChapterCommentsViewModel(
                    chapterId = chapterId,
                    commentRepository = container.commentRepository,
                    userRepository = container.userRepository,
                    gifRepository = container.gifRepository,
                    chapterLiveRepository = container.chapterLiveRepository,
                )
            }
        }
    }
}

private val PageResponseChapterCommentResponse.isLastPage: Boolean get() = page >= totalPages - 1

/** Keeps the mentions in step with what the composer does: a new draft starts with none but its own. */
private fun MentionAutocomplete.follow(action: ChapterCommentsAction.Composer) {
    when (action) {
        ChapterCommentsAction.StartNewThread, is ChapterCommentsAction.StartEdit -> forget()
        is ChapterCommentsAction.StartReply -> {
            forget()

            val pseudo = action.mentionedPseudo

            if (pseudo != null && action.toUserId != null) remember(action.toUserId, pseudo)
        }
        ChapterCommentsAction.CloseComposer -> {
            forget()
            cancelSearch()
        }
        is ChapterCommentsAction.PickMention -> remember(action.user.id, action.user.pseudo)
        else -> Unit
    }
}
