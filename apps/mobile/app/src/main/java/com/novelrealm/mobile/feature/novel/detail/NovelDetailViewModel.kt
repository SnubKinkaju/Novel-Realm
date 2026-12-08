package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode
import com.novelrealm.mobile.feature.novel.filter.ChapterViewEditor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.ServerUnavailable
import com.novelrealm.mobile.core.network.presentationMessage
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.novel.selection.ChapterMark
import com.novelrealm.mobile.feature.novel.resume.opening
import com.novelrealm.mobile.feature.novel.selection.markFor
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NovelDetailViewModel(
    private val novelId: Long,
    private val readingRepository: NovelReadingRepository,
    private val novelRepository: NovelRepository,
    private val chapterRepository: ChapterRepository,
    private val gestureStore: ChapterGestureStore,
    private val activityRepository: ChapterActivityRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(NovelDetailUiState(novelId = novelId,
        swipes = ChapterSwipeMode.stored(gestureStore.read())))
    val uiState: StateFlow<NovelDetailUiState> = mutableUiState.asStateFlow()

    private val changes = Mutex()

    private val views = ChapterViewEditor(novelId, readingRepository, viewModelScope, uiState, ::edit, changes)

    /** Whether the marks of the member arrived, which makes the page worth drawing again at its next opening. */
    private var marksKnown = false

    private val session = activityRepository.session()

    init {
        val seeded = seeded()

        if (seeded == null) {
            load()
        } else {
            marksKnown = true
            edit { seeded }
            fetch(refresh = true)
        }

        // The chapter the resume bar shows is made ready for the reader before the tap, the last one shown alone.
        viewModelScope.launch {
            uiState.map { state -> state.resumeTarget?.opening(state.resume) }.distinctUntilChanged()
                .collectLatest { opening -> opening?.let { chapterRepository.prepare(it.chapterId, it.percent) } }
        }
    }

    /** A page opened again in the session draws what it last showed, then refreshes it under the indicator. */
    private fun seeded(): NovelDetailUiState? {
        val novel = novelRepository.cachedDetail(novelId)
        val chapters = chapterRepository.cachedChapters(novelId)
        val reading = activityRepository.lastShown(novelId)

        return if (novel == null || chapters == null || reading == null) null
        else mutableUiState.value.shownAgain(novel, chapters, reading)
    }

    override fun onCleared() {
        if (marksKnown) activityRepository.remember(novelId, session, mutableUiState.value.readingShown())
    }

    fun onAction(action: NovelDetailAction) {
        when (action) {
            NovelDetailAction.Retry -> load()
            is NovelDetailAction.SetSwipes -> {
                gestureStore.write(action.mode.name)
                edit { it.copy(swipes = action.mode) }
            }
            is ChapterViewAction -> views.onAction(action)
            NovelDetailAction.Refresh -> load(refresh = true)
            NovelDetailAction.RefreshProgress -> refreshOnReturn()
            else -> {
                val change = mutableUiState.value.markFor(action)

                if (change == null) edit { it.after(action) } else viewModelScope.launch {
                    mark(change)
                }
            }
        }
    }

    private fun edit(transform: (NovelDetailUiState) -> NovelDetailUiState) {
        mutableUiState.update { transform(it).reordered() }
    }

    private fun load(refresh: Boolean = false) {
        if (refresh && mutableUiState.value.isRefreshing) return

        edit { if (refresh) it.copy(isRefreshing = true) else it.copy(isLoading = true, error = null) }
        fetch(refresh)
    }

    private fun fetch(refresh: Boolean) {
        viewModelScope.launch {
            val chapters = async { chapterRepository.getChapters(novelId).dataOrNull() }
            val progress = launch { refreshProgress() }
            val detail = novelRepository.getNovelDetail(novelId)

            if (!refresh && detail is ApiResult.Error) {
                edit {
                    it.copy(isLoading = false, error = detail.pageMessage(),
                        connectionFailed = detail.isConnectionFailure)
                }

                return@launch
            }

            if (!refresh) edit { it.showingNovel(detail) }

            val fetched = chapters.await()
            progress.join()
            edit { it.afterNovelLoad(detail, fetched, refresh) }
        }
    }

    /** Back from the reader only the reading moved, so [withView] false leaves the saved view of the list. */
    private suspend fun refreshProgress(withView: Boolean = true) = changes.withLock {
        coroutineScope {
            launch { refreshResume() }

            if (withView) launch { views.refresh() }

            refreshActivity()
        }
    }

    private fun refreshOnReturn() {
        val swipes = ChapterSwipeMode.stored(gestureStore.read())
        edit { it.copy(swipes = swipes) }

        if (!mutableUiState.value.isLoading) viewModelScope.launch { refreshProgress(withView = false) }
    }

    private suspend fun refreshActivity() {
        val activity = activityRepository.forNovel(novelId)

        if (activity.progress != null && activity.bookmarks != null) marksKnown = true
        edit {
            it.copy(progress = activity.progress ?: it.progress, favoriteChapterIds = activity.bookmarks
                ?: it.favoriteChapterIds)
        }
    }

    private suspend fun refreshResume() {
        readingRepository.resume(novelId).dataOrNull()?.let { response ->
            edit { it.copy(resume = response) }
        }
    }

    private suspend fun mark(request: ChapterMark) = changes.withLock {
        val before = mutableUiState.value
        val change = request.changing(before)
        edit { change.applyTo(it).copy(listError = null) }

        if (change.ids.isEmpty()) return@withLock

        when (val answer = readingRepository.mark(novelId, change.ids, change.enabled, change.bookmark)) {
            is ApiResult.Error -> edit { change.restore(it, before) }
            is ApiResult.Success -> {
                if (answer.data.size < change.ids.size) refreshActivity()

                if (!change.bookmark) refreshResume()
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                NovelDetailViewModel(
                    novelId = createSavedStateHandle().toRoute<NovelDetailRoute>().novelId,
                    readingRepository = container.novelReadingRepository,
                    novelRepository = container.novelRepository,
                    chapterRepository = container.chapterRepository,
                    gestureStore = container.chapterGestureStore,
                    activityRepository = container.chapterActivityRepository,
                )
            }
        }
    }
}

internal fun ApiResult.Error.pageMessage(): String = presentationMessage(ServerUnavailable)
