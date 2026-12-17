// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/history/HistoryViewModel.kt.
// Modified for Novel Realm: manga renamed novel; one onAction for the screen's calls; the chapter to open and the
// messages kept in the state instead of an event channel; the search matched whatever its case; adding to the library
// moved to HistoryFavoriteViewModel; no tracking; the dispatcher of the rows given; failures to clear history
// reported to the reader.
package com.novelrealm.mobile.feature.history.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.history.GetHistory
import com.novelrealm.mobile.core.data.history.GetNextChapters
import com.novelrealm.mobile.core.data.history.HistoryWithRelations
import com.novelrealm.mobile.core.data.history.RemoveHistory
import com.novelrealm.mobile.core.database.driver.SubscriberGate
import com.novelrealm.mobile.core.database.trace.TraceSection
import com.novelrealm.mobile.core.database.trace.tracedUntilFirst
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.history.rows.toHistoryUiModels
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

/**
 * History: the last chapter read of each novel, searched by title, from the phone's database alone. Its rows are built
 * on the computation dispatcher of [GetHistory], off the main thread.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    getHistory: GetHistory,
    private val getNextChapters: GetNextChapters,
    private val removeHistory: RemoveHistory,
) : ViewModel() {

    private val subscriberGate = SubscriberGate()

    private val searchQuery = MutableStateFlow<String?>(null)

    private val screen = MutableStateFlow(HistoryUiState())

    private var noticeCount = 0

    // As Mihon's, a failed read ends only the read of its query, so the next search reads again
    private val history = searchQuery
        .flatMapLatest { query ->
            getHistory.subscribe(query.orEmpty().lowercase())
                .distinctUntilChanged()
                .map { it.toHistoryUiModels(ZoneId.systemDefault()) }
                .flowOn(getHistory.computation)
                .catch {
                    notify(R.string.history_load_failed_message)
                    emit(emptyList())
                }
        }
        .tracedUntilFirst(TraceSection.HistoryFirst)
        .stateIn(viewModelScope + subscriberGate, SharingStarted.Eagerly, null)

    val uiState: StateFlow<HistoryUiState> = combine(searchQuery, history, screen) { query, list, ui ->
        ui.copy(searchQuery = query, list = list)
    }.stateIn(viewModelScope + subscriberGate, subscriberGate.whileSubscribed(5.seconds), HistoryUiState())

    fun onAction(action: HistoryAction) {
        when (action) {
            is HistoryAction.Search -> searchQuery.value = action.query
            is HistoryAction.Resume -> resume(action.novelId, action.chapterId)
            HistoryAction.ResumeLast -> resumeLast()
            HistoryAction.Opened -> screen.update { it.copy(openChapterId = null) }
            is HistoryAction.OpenNovel -> Unit
            is HistoryAction.ShowDialog -> screen.update { it.copy(dialog = action.dialog) }
            HistoryAction.DismissDialog -> screen.update { it.copy(dialog = null) }
            is HistoryAction.Remove -> remove(action.history, action.everything)
            HistoryAction.RemoveAll -> clearHistory(wholeHistory = true) { removeHistory.awaitAll() }
            is HistoryAction.NoticeShown -> screen.update { ui -> ui.copy(notices = ui.notices.filterNot {
                it.id == action.id
            }) }
        }
    }

    private fun resume(novelId: Long, chapterId: Long) {
        viewModelScope.launch { open(getNextChapters.await(novelId, chapterId, onlyUnread = false).firstOrNull()) }
    }

    /** The chapter to read after the last reading of History, as a new tap on Mihon's History tab opens it. */
    private fun resumeLast() {
        viewModelScope.launch { open(getNextChapters.await(onlyUnread = false).firstOrNull()) }
    }

    private fun open(next: Chapter?) {
        if (next == null) {
            notify(R.string.history_no_next_chapter_message)
        } else {
            screen.update { it.copy(openChapterId = next.id, notices = emptyList()) }
        }
    }

    private fun remove(history: HistoryWithRelations, everything: Boolean) {
        clearHistory(wholeHistory = false) {
            if (everything) removeHistory.await(history.novelId) else removeHistory.await(history)
        }
    }

    private fun clearHistory(wholeHistory: Boolean, clear: suspend () -> Unit) {
        screen.update { it.copy(dialog = null) }

        viewModelScope.launch {
            val result = runCatching { clear() }
            currentCoroutineContext().ensureActive()

            when {
                result.isFailure -> notify(R.string.history_clear_failed_message)
                wholeHistory -> notify(R.string.history_cleared_message)
            }
        }
    }

    private fun notify(message: Int) {
        val notice = NrNotice("history-${noticeCount++}", UiText.Resource(message))

        screen.update { it.copy(notices = listOf(notice)) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val interactors = appContainer().interactors

                HistoryViewModel(interactors.getHistory, interactors.getNextChapters, interactors.removeHistory)
            }
        }
    }
}
