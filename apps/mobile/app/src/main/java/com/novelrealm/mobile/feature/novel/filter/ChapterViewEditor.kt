package com.novelrealm.mobile.feature.novel.filter

import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.feature.novel.detail.ChapterViewAction
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState
import com.novelrealm.mobile.feature.novel.detail.REFRESH_FAILED
import com.novelrealm.mobile.feature.novel.detail.after
import com.novelrealm.mobile.feature.novel.detail.pageMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The view of the chapter list the member saves on the server: its filters, sort and display. Its writes take
 * [changes], the lock the page's other reads and marks take, so that a view never lands between them.
 */
internal class ChapterViewEditor(
    private val novelId: Long,
    private val reading: NovelReadingRepository,
    private val scope: CoroutineScope,
    private val state: StateFlow<NovelDetailUiState>,
    private val edit: ((NovelDetailUiState) -> NovelDetailUiState) -> Unit,
    private val changes: Mutex,
) {
    fun onAction(action: ChapterViewAction) {
        when (action) {
            NovelDetailAction.ClearFilters -> {
                val cleared = state.value.filter.copy(
                    query = "", read = ReadFilter.ALL, bookmarkedOnly = false,
                )

                changeView(NovelDetailAction.ChangeFilter(cleared))
            }

            is NovelDetailAction.ChangeFilter -> changeView(action)
            is NovelDetailAction.ShowFilters -> openFilters(action.open)
            is NovelDetailAction.ApplyView -> applyView(action)
        }
    }

    suspend fun refresh() {
        reading.view(novelId).dataOrNull()?.let { view ->
            edit { it.showView(view) }
        }
    }

    private fun openFilters(open: Boolean) {
        if (open && state.value.viewSaving) return

        edit { it.copy(filtersOpen = open, viewError = null) }

        if (open && state.value.savedView == null) scope.launch {
            changes.withLock {
                refresh()

                if (state.value.savedView == null) {
                    edit { it.copy(viewError = REFRESH_FAILED) }
                }
            }
        }
    }

    private fun applyView(action: NovelDetailAction.ApplyView) {
        if (state.value.viewSaving) return

        edit { it.copy(viewSaving = true, viewError = null) }
        scope.launch {
            changes.withLock {
                val write = reading.saveView(novelId, action.account, action.request)
                val view = when (write) {
                    is ApiResult.Success -> reading.view(novelId)
                    is ApiResult.Error -> write
                }

                edit { current ->
                    when (view) {
                        is ApiResult.Success -> current.showView(view.data)
                            .copy(filtersOpen = action.keepOpen && current.filtersOpen, viewSaving = false)
                        is ApiResult.Error -> current.copy(viewSaving = false, viewError = view.pageMessage())
                    }
                }
            }
        }
    }

    private fun changeView(action: NovelDetailAction.ChangeFilter) {
        val current = state.value

        if (action.filter.query != current.filter.query) {
            edit { latest ->
                latest.after(NovelDetailAction.ChangeFilter(latest.filter.copy(query = action.filter.query)))
            }
        }

        if (action.filter.copy(query = current.filter.query) == current.filter) return

        scope.launch {
            changes.withLock {
                if (state.value.savedView == null) refresh()

                val result = state.value.savedView?.let { latest ->
                    val request = current.copy(savedView = latest).viewRequest(action.filter)
                    reading.saveView(novelId, false, request)
                }

                if (result is ApiResult.Success) {
                    refresh()
                } else {
                    edit { it.copy(listError = REFRESH_FAILED) }
                }
            }
        }
    }
}
