package com.novelrealm.mobile.feature.inbox.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.SocialNoticeResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.inbox.InboxRepository
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class InboxViewModel(
    private val inboxRepository: InboxRepository,
    private val novels: NovelRepository,
    private val relationships: RelationshipRepository,
    viewerId: Long? = null,
) : ViewModel() {
    private val state = MutableStateFlow(InboxUiState(viewerId = viewerId))
    val uiState: StateFlow<InboxUiState> = state.asStateFlow()
    private val receiptWrites = Mutex()
    private var pageJob: Job? = null
    private val loadingCovers = mutableSetOf<Long>()
    private var loadedPages = 1

    init {
        viewModelScope.launch { inboxRepository.changes.collect { load() } }
    }

    fun onAction(action: InboxAction) {
        when (action) {
            InboxAction.Back, is InboxAction.OpenNovel, is InboxAction.OpenMember -> Unit
            InboxAction.Retry -> load()
            InboxAction.LoadMore -> loadMore()
            is InboxAction.ShowUnreadOnly -> filter(action.unreadOnly)
            InboxAction.MarkAllRead -> if (state.value.visibleCount > 0) write(null, true)
            is InboxAction.Open -> change(action.ids, true)
            is InboxAction.ChangeRead -> change(action.ids, action.read)
            is InboxAction.AnswerRequest -> answer(action.notice, action.accept)
            InboxAction.Unavailable -> state.update { it.withMessage(
                UiText.Resource(R.string.inbox_overview_content_unavailable_message)) }
            is InboxAction.MessageShown -> state.update { inbox -> inbox.copy(notices = inbox.notices.filterNot {
                it.id == action.id }) }
        }
    }

    private fun filter(unreadOnly: Boolean) {
        if (unreadOnly == state.value.unreadOnly) return
        loadedPages = 1
        state.update { it.copy(unreadOnly = unreadOnly, notifications = emptyList(), nextCursor = null) }
        load()
    }

    private fun load() {
        pageJob?.cancel()

        val unreadOnly = state.value.unreadOnly
        state.update { it.copy(isLoading = true, isLoadingMore = false, error = null, pageError = null) }
        pageJob = viewModelScope.launch {
            when (val result = inboxRepository.firstPages(unreadOnly, loadedPages)) {
                is ApiResult.Error -> state.update { it.copy(isLoading = false,
                    error = result.toUiText(HttpMessagePolicy.Sanitized),
                    offline = result.isConnectionFailure) }
                is ApiResult.Success -> {
                    val page = result.data.page
                    loadedPages = result.data.depth
                    state.update { it.copy(isLoading = false, offline = false, notifications = page.items,
                        nextCursor = page.nextCursor, unreadCount = page.unreadCount) }
                    loadCovers(page.items)
                }
            }
        }
    }

    private fun loadMore() {
        val current = state.value
        val cursor = current.nextCursor ?: return

        if (current.isLoading || current.isLoadingMore) return
        state.update { it.copy(isLoadingMore = true, pageError = null) }

        pageJob = viewModelScope.launch {
            when (val result = inboxRepository.page(current.unreadOnly, cursor)) {
                is ApiResult.Success -> {
                    loadedPages++
                    state.update { it.copy(isLoadingMore = false, nextCursor = result.data.nextCursor,
                        notifications = (it.notifications + result.data.items).distinctBy { row -> row.id },
                        unreadCount = result.data.unreadCount) }
                    loadCovers(result.data.items)
                }
                is ApiResult.Error -> state.update { it.copy(isLoadingMore = false,
                    pageError = result.toUiText(HttpMessagePolicy.Sanitized)) }
            }
        }
    }

    private fun loadCovers(rows: List<SocialNoticeResponse>) {
        rows.filter { it.kind == "NEW_CHAPTER" }.mapNotNull { it.novelId }.distinct().forEach { id ->
            if (id !in state.value.covers && loadingCovers.add(id)) viewModelScope.launch {
                try {
                    novels.cardBook(id)?.coverImageUrl?.let { url ->
                        state.update { it.copy(covers = it.covers + (id to url)) }
                    }
                } finally {
                    loadingCovers.remove(id)
                }
            }
        }
    }

    /** The server deletes the notice of an answered request: its row goes at once, and the refresh confirms it. */
    private fun answer(notice: SocialNoticeResponse, accept: Boolean) {
        val member = notice.actorId ?: return

        if (notice.id in state.value.answering) return
        state.update { it.copy(answering = it.answering + notice.id) }

        viewModelScope.launch {
            val result = relationships.change(member, if (accept) MemberCommand.Accept else MemberCommand.Refuse)

            state.update { inbox ->
                val answered = inbox.copy(answering = inbox.answering - notice.id)

                if (result is ApiResult.Error) answered.withMessage(result.toUiText(HttpMessagePolicy.Sanitized))
                else answered.copy(notifications = answered.notifications.filterNot { it.id == notice.id })
            }

            if (result is ApiResult.Success) inboxRepository.refresh()
        }
    }

    private fun change(ids: Set<String>, read: Boolean) {
        val current = state.value

        if (current.readingAll) return
        current.notifications.filter { it.id in ids && it.read != read && it.id !in current.reading }
            .forEach { write(it.id, read) }
    }

    private fun write(id: String?, read: Boolean) {
        state.update { if (id == null) it.copy(readingAll = true) else it.copy(reading = it.reading + (id to read)) }

        viewModelScope.launch {
            val result = withContext(NonCancellable) {
                receiptWrites.withLock {
                    if (id == null || read) inboxRepository.acknowledge(id) else inboxRepository.markUnread(id)
                }
            }

            state.update { it.afterRead(id, read, result) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                InboxViewModel(container.inboxRepository, container.novelRepository, container.relationshipRepository,
                    container.sessionStore.userId())
            }
        }
    }
}
