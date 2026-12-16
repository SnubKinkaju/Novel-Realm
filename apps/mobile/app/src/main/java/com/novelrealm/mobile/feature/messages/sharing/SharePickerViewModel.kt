package com.novelrealm.mobile.feature.messages.sharing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.communitypick.AwaitNovelLink
import com.novelrealm.mobile.core.data.communitypick.CommunityPickRepository
import com.novelrealm.mobile.core.data.passage.QuoteFilter
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.messages.chrome.wording
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SEARCH_DELAY = 220L

/**
 * The picker of one kind of share: the [rows] of the [query], under the [recent] novels read; [book] is the novel
 * whose chapters list. [linking] while the server learns the book picked, then [picked] holds the card to send.
 */
internal data class SharePickerUiState(val kind: MessageKind = MessageKind.NOVEL, val query: String = "",
    val book: ShareBook? = null, val recent: List<ShareChoice> = emptyList(),
    val rows: List<ShareChoice> = emptyList(), val more: Boolean = false, val loading: Boolean = true,
    val error: UiText? = null, val linking: Boolean = false, val picked: MessageShareResponse? = null)

internal sealed interface SharePickerAction {
    data class Kind(val kind: MessageKind) : SharePickerAction
    data class Search(val query: String) : SharePickerAction
    data class Book(val book: ShareBook?) : SharePickerAction
    data class Pick(val row: ShareChoice) : SharePickerAction
    data object Picked : SharePickerAction
    data object More : SharePickerAction
    data object Retry : SharePickerAction
}

/**
 * The picker of what a message shares (decision D13): the novels and chapters of the phone, its library, History and
 * every novel opened, and the member's quotes from the server. A book picked is sent by the server's ids, which the
 * link lane gives it at once when the server does not know it yet.
 */
internal class SharePickerViewModel(
    private val quotes: QuoteRepository,
    private val picks: CommunityPickRepository,
    private val links: AwaitNovelLink,
) : ViewModel() {
    private val state = MutableStateFlow(SharePickerUiState())
    val uiState: StateFlow<SharePickerUiState> = state
    private var job: Job? = null
    private var page = 0

    fun onAction(action: SharePickerAction) {
        when (action) {
            is SharePickerAction.Kind -> state.value = SharePickerUiState(kind = action.kind)
            is SharePickerAction.Search -> state.update { it.copy(query = action.query, rows = emptyList()) }
            is SharePickerAction.Book -> state.update { it.copy(book = action.book, query = "", rows = emptyList()) }
            is SharePickerAction.Pick -> pick(action.row)
            SharePickerAction.Picked -> state.update { it.copy(picked = null) }
            SharePickerAction.More -> if (state.value.loading || !state.value.more) return
            SharePickerAction.Retry -> Unit
        }

        if (action !is SharePickerAction.Pick && action != SharePickerAction.Picked) {
            load(more = action == SharePickerAction.More)
        }
    }

    private fun pick(row: ShareChoice) {
        val card = row.card
        val book = row.book

        if (card != null) return state.update { it.copy(picked = card) }

        if (book == null || state.value.linking) return

        state.update { it.copy(linking = true, error = null) }
        viewModelScope.launch {
            val link = links.await(book.novelId, book.chapterId)

            state.update {
                if (link == null) it.copy(linking = false, error = UiText.Resource(R.string.ui_community_link_pending))
                else it.copy(linking = false, picked = book.card(link))
            }
        }
    }

    private fun load(more: Boolean = false) {
        job?.cancel()

        if (!more) page = 0
        state.update { it.copy(loading = true, error = null) }

        val cur = state.value
        job = viewModelScope.launch {
            if (cur.query.isNotBlank() && !more) delay(SEARCH_DELAY)

            val book = cur.book

            when {
                cur.kind == MessageKind.QUOTE -> quotePage(cur.query)
                book == null -> novels(cur.kind, cur.query)
                else -> chapters(book, cur.query)
            }
        }
    }

    private suspend fun novels(kind: MessageKind, query: String) {
        val novels = picks.novels(query)
        val recent = if (query.isBlank()) recentReads(novels, kind) else emptyList()

        state.update { it.copy(loading = false, recent = recent, rows = novels.map(::novelChoice), more = false) }
    }

    private suspend fun chapters(book: ShareBook, query: String) {
        val rows = chapterChoices(book, picks.chapters(book.novelId), query.trim())

        state.update { it.copy(loading = false, rows = rows, more = false) }
    }

    private suspend fun quotePage(query: String) {
        when (val result = quotes.list(QuoteFilter(query = query), page)) {
            is ApiResult.Success -> loaded(result.data.content.map(::quoteChoice), page + 1 < result.data.totalPages)
            is ApiResult.Error -> failed(result)
        }
    }

    private fun loaded(rows: List<ShareChoice>, more: Boolean) {
        state.update { it.copy(loading = false, rows = if (page == 0) rows else it.rows + rows, more = more) }
        page++
    }

    private fun failed(error: ApiResult.Error) = state.update { it.copy(error = error.wording(), loading = false) }

    companion object {
        val Factory = viewModelFactory { initializer {
            val books = appContainer().communityBooks

            SharePickerViewModel(appContainer().quoteRepository, books.picks, books.links)
        } }
    }
}
