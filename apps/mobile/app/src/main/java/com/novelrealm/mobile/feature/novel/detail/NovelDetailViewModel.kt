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
import com.novelrealm.mobile.core.data.reading.NovelReadingShown
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.ServerUnavailable
import com.novelrealm.mobile.core.ui.error.toUiText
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

    /** Whether the page read the sites of a novel the server listed no chapter of, which Mihon does once. */
    private var sitesRead = false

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

        // The chapter the resume bar shows is made ready for the reader before the tap, the last one shown alone, from
        // what the device keeps: the page reads no site before the member opens a chapter.
        viewModelScope.launch {
            uiState.map { state -> state.resumeTarget?.opening(state.resume) }.distinctUntilChanged()
                .collectLatest { opening ->
                    opening?.let { chapterRepository.prepare(novelId, it.chapterId, it.percent, keptOnly = true) }
                }
        }
    }

    /**
     * A page opened again in the session draws what it last showed, then refreshes it under the indicator; so does a
     * page the reader opened over, whose novel and marks the reader read. The marks the reader recorded since win.
     */
    private fun seeded(): NovelDetailUiState? {
        val novel = novelRepository.cachedDetail(novelId)
        val chapters = chapterRepository.cachedChapters(novelId)
        val marks = activityRepository.kept.of(novelId)
        val shown = activityRepository.lastShown(novelId)
        val reading = marks?.let { known ->
            (shown ?: NovelReadingShown(emptyMap(), emptySet(), null, null))
                .copy(progress = known.progress.orEmpty(), bookmarks = known.bookmarks.orEmpty())
        } ?: shown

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
            NovelDetailAction.Refresh -> load(refresh = true, fromSites = true)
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

    private fun load(refresh: Boolean = false, fromSites: Boolean = false) {
        if (refresh && mutableUiState.value.isRefreshing) return

        edit { if (refresh) it.copy(isRefreshing = true) else it.copy(isLoading = true, error = null) }
        fetch(refresh, fromSites)
    }

    /**
     * The pull to refresh reads the chapters of the sites too, [fromSites], as Mihon's refreshes from the source; so
     * does the first list that holds no chapter, as Mihon reads the chapters of a manga it holds none of.
     */
    private fun fetch(refresh: Boolean, fromSites: Boolean = false) {
        val chapterList = if (fromSites) chapterRepository::refreshChapters else chapterRepository::getChapters

        viewModelScope.launch {
            val chapters = async { chapterList(novelId).dataOrNull() }

            val progress = launch { refreshProgress() }
            val detail = novelRepository.getNovelDetail(novelId)

            if (!refresh && detail is ApiResult.Error) {
                edit {
                    it.copy(isLoading = false, error = detail.toUiText(ServerUnavailable),
                        connectionFailed = detail.isConnectionFailure)
                }

                return@launch
            }

            if (!refresh) edit { it.showingNovel(detail) }

            // As Mihon's header names the source of a manga: the site of the novel, and whether its extension is added.
            detail.dataOrNull()?.let { novel ->
                launch {
                    val site = novelRepository.siteOf(novel)

                    edit { it.copy(site = site) }
                }
            }

            val fetched = chapters.await()
            progress.join()
            edit { it.afterNovelLoad(detail, fetched, refresh) }

            if (fetched?.isEmpty() == true && !fromSites && !sitesRead) {
                sitesRead = true
                load(refresh = true, fromSites = true)
            }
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

    /**
     * Back from the reader, the page shows the marks the reader recorded, as Mihon's page reads them from its
     * database, and asks the server only where to resume; without them, it asks for the marks too.
     */
    private fun refreshOnReturn() {
        val swipes = ChapterSwipeMode.stored(gestureStore.read())
        val known = activityRepository.kept.of(novelId)

        edit {
            it.copy(swipes = swipes, progress = known?.progress ?: it.progress,
                favoriteChapterIds = known?.bookmarks ?: it.favoriteChapterIds)
        }

        if (mutableUiState.value.isLoading) return

        viewModelScope.launch {
            if (known == null) refreshProgress(withView = false) else changes.withLock { refreshResume() }
        }
    }

    /** The marks as the memory keeps them once the server answered: the reader's, recorded meanwhile, stay. */
    private suspend fun refreshActivity() {
        val answer = activityRepository.forNovel(novelId)
        val activity = activityRepository.kept.of(novelId) ?: answer

        if (answer.progress != null && answer.bookmarks != null) marksKnown = true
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

        val marked = mutableUiState.value

        activityRepository.kept.replace(novelId, marked.progress, marked.favoriteChapterIds)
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

