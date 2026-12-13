package com.novelrealm.mobile.feature.messages.sharing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.passage.QuoteFilter
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.messages.chrome.wording
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SEARCH_DELAY = 220L
private const val RECENT_NOVELS = 10

/** A row of the picker; [direct] attaches at once, even where a novel would open its chapters. */
internal data class ShareChoice(val label: UiText, val detail: UiText, val card: MessageShareResponse,
    val direct: Boolean = false, val current: Boolean = false)

internal data class SharePickerUiState(val kind: MessageKind = MessageKind.NOVEL, val query: String = "",
    val book: MessageShareResponse? = null, val recent: List<ShareChoice> = emptyList(),
    val rows: List<ShareChoice> = emptyList(), val more: Boolean = false, val loading: Boolean = true,
    val error: UiText? = null)

internal sealed interface SharePickerAction {
    data class Kind(val kind: MessageKind) : SharePickerAction
    data class Search(val query: String) : SharePickerAction
    data class Book(val card: MessageShareResponse?) : SharePickerAction
    data object More : SharePickerAction
    data object Retry : SharePickerAction
}

/** « Chapitre 12 », with « · title » only when the title says more than the number it repeats. */
internal fun chapterLabel(number: Int, title: String?): UiText {
    val base = UiText.Resource(R.string.messages_share_chapter_number_label, listOf(number))
    val numbered = Regex("""^(?:(?:chapitre|chapter|ch\.?)\s*)?$number\s*(?:[-:.\u2013\u2014]\s*|$)""",
        RegexOption.IGNORE_CASE)
    val named = title?.trim()?.let { start ->
        generateSequence(start) { it.replaceFirst(numbered, "").trim().takeIf { rest -> rest != it } }.last()
    }?.takeIf { it.isNotEmpty() }

    return if (named == null) base else UiText.Resource(R.string.messages_share_chapter_with_title,
        listOf(number, named))
}

/** The novels of the reader's history, newest first and each once, for « Lus récemment » and « Reprendre ». */
internal fun recentReads(history: List<HistoryEntryResponse>, kind: MessageKind): List<ShareChoice> =
    history.sortedByDescending { it.readAt }.distinctBy { it.novelId }.take(RECENT_NOVELS).map { entry ->
        val novel = MessageShareResponse(null, null, null, entry.novelCoverImageUrl, entry.novelId, entry.novelTitle,
            null, null, false, false)

        if (kind == MessageKind.CHAPTER) ShareChoice(UiText.Resource(R.string.messages_share_recent_chapter,
            listOf(entry.novelTitle, entry.chapterNumber)),
            chapterLabel(entry.chapterNumber, entry.chapterTitle),
            novel.copy(chapterId = entry.chapterId, chapterNumber = entry.chapterNumber), direct = true)
        else ShareChoice(UiText.Raw(entry.novelTitle), UiText.Resource(R.string.messages_preview_novel_label), novel)
    }

internal class SharePickerViewModel(private val novels: NovelRepository, private val chapters: ChapterRepository,
    private val quotes: QuoteRepository, private val history: HistoryRepository) : ViewModel() {
    private val state = MutableStateFlow(SharePickerUiState())
    val uiState: StateFlow<SharePickerUiState> = state
    private var job: Job? = null
    private var page = 0
    private var reads: List<HistoryEntryResponse> = emptyList()
    private var fetchedBook: Long? = null

    fun onAction(action: SharePickerAction) {
        when (action) {
            is SharePickerAction.Kind -> {
                state.value = SharePickerUiState(kind = action.kind)
                loadRecent(action.kind)
            }
            is SharePickerAction.Search -> state.update { it.copy(query = action.query, rows = emptyList()) }
            is SharePickerAction.Book -> {
                fetchedBook = null
                state.update { it.copy(book = action.card, query = "", rows = emptyList()) }
            }
            SharePickerAction.More -> if (state.value.loading || !state.value.more) return
            SharePickerAction.Retry -> Unit
        }

        load(more = action == SharePickerAction.More)
    }

    private fun loadRecent(kind: MessageKind) {
        if (kind == MessageKind.QUOTE) return

        viewModelScope.launch {
            reads = history.getHistory(0).dataOrNull()?.content.orEmpty()
            state.update { if (it.kind == kind) it.copy(recent = recentReads(reads, kind)) else it }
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
                book == null -> bookPage(cur.query)
                else -> chapterList(book, cur.query)
            }
        }
    }

    /**
     * Each query filters the list of the book in memory. A list another screen fetched shows at once, and choosing
     * the book fetches it once more, for the chapters published since; an offline fallback never replaces it.
     */
    private suspend fun chapterList(book: MessageShareResponse, query: String) {
        val held = chapters.cachedChapters(book.novelId)

        if (held != null) showChapters(book, held, query)

        if (held != null && fetchedBook == book.novelId) return

        val result = chapters.getChapters(book.novelId)
        fetchedBook = book.novelId

        when (result) {
            is ApiResult.Success -> showChapters(book, chapters.cachedChapters(book.novelId) ?: result.data, query)
            is ApiResult.Error -> if (held == null) failed(result)
        }
    }

    private fun showChapters(book: MessageShareResponse, list: List<ChapterResponse>, query: String) {
        val current = reads.firstOrNull { it.novelId == book.novelId }?.chapterId
        val rows = list.filter { it.chapterNumber.toString().contains(query, ignoreCase = true) ||
            it.title.contains(query, ignoreCase = true) }.map {
            ShareChoice(chapterLabel(it.chapterNumber, it.title), UiText.Raw(book.novelTitle),
                book.copy(chapterId = it.id, chapterNumber = it.chapterNumber), current = it.id == current)
        }

        state.update { it.copy(loading = false, rows = rows, more = false) }
    }

    private suspend fun bookPage(query: String) {
        when (val result = novels.getNovels(page, NovelFilter(query))) {
            is ApiResult.Success -> loaded(result.data.content.map { book -> ShareChoice(UiText.Raw(book.title),
                UiText.Resource(R.string.messages_preview_novel_label),
                MessageShareResponse(null, null, null, book.coverImageUrl, book.id, book.title, null, null, false,
                    false))
            }, page + 1 < result.data.totalPages)
            is ApiResult.Error -> failed(result)
        }
    }

    private suspend fun quotePage(query: String) {
        when (val result = quotes.list(QuoteFilter(query = query), page)) {
            is ApiResult.Success -> loaded(result.data.content.map { q -> ShareChoice(UiText.Raw(q.quotedText),
                UiText.Raw(q.novelTitle),
                MessageShareResponse(null, q.chapterId, q.chapterNumber, q.novelCoverUrl, q.novelId,
                    q.novelTitle, q.id, q.quotedText, q.spoiler, false))
            }, page + 1 < result.data.totalPages)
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
            val c = appContainer()
            SharePickerViewModel(c.novelRepository, c.chapterRepository, c.quoteRepository, c.historyRepository)
        } }
    }
}
