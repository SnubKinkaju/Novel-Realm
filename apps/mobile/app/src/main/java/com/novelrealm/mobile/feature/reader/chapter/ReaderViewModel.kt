package com.novelrealm.mobile.feature.reader.chapter

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.chapteractivity.PassageLanding
import com.novelrealm.mobile.core.data.chapteractivity.PlacedChapter
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.reading.ChapterActivity
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository as NovelMarksRepository
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.ServerUnavailable
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.reader.failure.readerSiteFailure
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The chapter being read, its neighbours, and the reading progress the server keeps. The reading preferences come
 * from the same store as Profile › Reading, so that a change made from the reader shows there at once.
 *
 * The [marks] of the novel the page of the novel or an earlier reading left in memory open the chapter on its
 * position at once, as Mihon reads its own database; without them, the chapter waits for those of the server, fetched
 * beside its text. What the reader records goes into them too, for the page of the novel to show on its return.
 */
class ReaderViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val chapterRepository: ChapterRepository,
    private val marks: NovelMarksRepository,
    private val preferencesStore: PreferencesStore,
    private val chapterActivity: ChapterActivityRepository,
) : ViewModel() {

    private val reading = MutableStateFlow(ReaderUiState(route = savedStateHandle.readingRoute()))

    val uiState: StateFlow<ReaderUiState> = combine(reading, preferencesStore.state) { state, preferences ->
        state.copy(preferences = preferences.reader)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = reading.value.copy(preferences = preferencesStore.state.value.reader),
    )

    private val novelId = reading.value.route.novelId

    private val progress = ReaderProgress({ reading.value.chapter?.id }, { recorded ->
        reading.update { if (it.chapter?.id == recorded.chapterId) it.copy(isRead = recorded.read) else it }
        marks.kept.record(novelId, recorded)
    }, marks.progressRepository, ::write, ::notice)

    private val favorites = ReaderFavorites(marks.favoriteRepository, { id, favorite ->
        reading.update { if (it.chapter?.id == id) it.copy(isFavorite = favorite) else it }
        marks.kept.bookmark(novelId, id, favorite)
    }, ::write, ::notice)

    private val writes = Mutex()
    private var noticeId = 0L
    private var opened: Long? = null
    private var requestedChapter = savedStateHandle.readingChapter(reading.value.route)
    private var load: Job? = null
    private var prepared: Long? = null

    /** The progress and the bookmarks of the novel, which the resume position and the bookmark icon need. */
    private val personalLoaded = CompletableDeferred<Unit>()
    private var personalMissing = false

    init {
        marks.kept.of(novelId)?.let { known ->
            adopt(known)
            personalLoaded.complete(Unit)
        }

        loadChapter(requestedChapter)
        viewModelScope.launch {
            launch { loadChapterList(novelId) }
            loadPersonal()
            personalLoaded.complete(Unit)
        }
    }

    fun onAction(action: ReaderAction) {
        when (action) {
            ReaderAction.OpenPrevious -> loadChapter(reading.value.previousChapter?.id, ChapterLoad.ADJACENT)
            ReaderAction.OpenNext -> loadChapter(reading.value.nextChapter?.id, ChapterLoad.ADJACENT)
            ReaderAction.Retry -> loadChapter(requestedChapter, ChapterLoad.RETRY)
            is ReaderAction.ScrollPercent -> progress.onScroll(action)
            is ReaderAction.ChapterShown -> shown(action.chapterId)
            ReaderAction.Finish -> progress.recordScroll(FINISHED_PERCENT)
            ReaderAction.ToggleFavorite -> reading.value.chapter?.let {
                favorites.set(it.id, !reading.value.isFavorite)
            }
            is ReaderAction.DismissNotice -> reading.update { state ->
                state.copy(notices = state.notices.filterNot { it.id == action.id })
            }
            is ReaderAction.UpdatePreferences -> preferencesStore.updateReader(action.transform)
            ReaderAction.ResetPreferences -> preferencesStore.resetReader()
            else -> Unit
        }
    }

    private fun notice(message: UiText) {
        val next = ReaderNotice(++noticeId, message)
        reading.update { it.copy(notices = it.notices + next) }
    }

    /** The marks kept while fresh, else the server's, which the chapter shown takes when they arrive after it. */
    private suspend fun loadPersonal() {
        val activity = marks.recent(novelId)

        adopt(activity)
        personalMissing = activity.progress == null || activity.bookmarks == null

        if (!personalMissing) marks.kept.replace(novelId, progress.entries, favorites.ids)
    }

    private fun adopt(activity: ChapterActivity) {
        activity.progress?.let(progress::adopt)
        activity.bookmarks?.let(favorites::adopt)
        reading.update { state ->
            val shown = state.chapter?.id ?: return@update state

            state.copy(isFavorite = shown in favorites.ids, isRead = progress.entries[shown]?.read == true)
        }
    }

    /**
     * A retry fetches again what the first opening missed: the list, and the progress and bookmarks as long as no
     * chapter has shown, since a shown chapter may have changed them locally.
     */
    private fun CoroutineScope.retryNovel(): Job? {
        val state = reading.value

        if (state.chapters.isEmpty()) launch { loadChapterList(state.route.novelId) }

        return if (personalMissing && state.chapter == null) launch { loadPersonal() } else null
    }

    /** The list the novel page just fetched serves, unless it predates the chapter asked for. */
    private suspend fun loadChapterList(novelId: Long) {
        val requested = requestedChapter
        val cached = chapterRepository.cachedChapters(novelId)?.takeIf { list -> list.any { it.id == requested } }
        val loaded = cached ?: chapterRepository.getChapters(novelId).dataOrNull() ?: return

        reading.update { it.withChapters(loaded) }
        prefetchNext()
    }

    private fun loadChapter(chapterId: Long?, kind: ChapterLoad = ChapterLoad.OPEN) {
        if (chapterId == null || (kind == ChapterLoad.RETRY && reading.value.isLoading)) return
        load?.cancel()
        requestedChapter = chapterId
        reading.update { it.loading(adjacent = kind == ChapterLoad.ADJACENT) }

        load = viewModelScope.launch {
            val marks = chapterActivity.requestMarks(chapterId, viewModelScope)
            val target = reading.value.route.passageAnchor(chapterId, chapterActivity, viewModelScope)
            val personal = if (kind == ChapterLoad.RETRY) retryNovel() else null

            val result = chapterRepository.getChapter(reading.value.route.novelId, chapterId)
            personalLoaded.await()
            personal?.join()

            if (result is ApiResult.Success) {
                chapterActivity.awaitMarks(chapterId, marks, preferencesStore.state.value.reader)
            }

            when (result) {
                is ApiResult.Success -> showChapter(chapterId, result.data, chapterActivity.place(result.data, target))
                is ApiResult.Error -> reading.update {
                    it.copy(isLoading = false, loadingAdjacent = false, error = result.toUiText(ServerUnavailable),
                        siteFailure = result.readerSiteFailure())
                }
            }
        }
    }

    /** Shows [chapter] once its paragraphs are hashed, which its marks and the passage it opens on are [placed] by. */
    private fun showChapter(chapterId: Long, chapter: ChapterText, placed: PlacedChapter) {
        val saved = progress.entries[chapterId]
        val route = savedStateHandle.showReading(chapterId, reading.value.route)
        val percent = route.openingPercent(chapterId, progress.entries)
        // The page composes only the paragraphs on screen: those below come in the next frames, whose words the
        // worker shapes meanwhile. A chapter prepared ahead is already shaped, and is left alone.
        chapterRepository.shape(chapterId, chapter.content, percent)
        progress.beginChapter(chapterId)
        opened = null

        reading.update {
            it.copy(
                route = route,
                isLoading = false,
                loadingAdjacent = false,
                error = null,
                siteFailure = null,
                chapter = chapter,
                initialPercent = percent,
                initialPercentCountsText = progress.countsText(chapterId),
                isFavorite = chapterId in favorites.ids,
                isRead = saved?.read == true,
                anchors = placed.anchors,
                passage = placed.landing,
            ).withNeighbours()
        }

        // A comment whose passage is gone opens its thread apart; a quote has none, and says it is gone.
        if (placed.landing is PassageLanding.Moved && route.commentId == NO_COMMENT) {
            notice(UiText.Resource(R.string.reader_quote_moved_notice))
        }
    }

    /**
     * As Mihon does, the next chapter is fetched once the current one shows, so that opening it takes no wait; the
     * marks under its paragraphs too, so that they show with its text, and its words shaped, so that its first frame
     * does not shape them.
     */
    private fun prefetchNext() {
        val state = reading.value
        val next = state.nextChapter?.id ?: return

        if (opened != state.chapter?.id || prepared == next) return
        prepared = next
        viewModelScope.launch {
            chapterRepository.prepare(state.route.novelId, next, state.route.openingPercent(next, progress.entries))
        }
    }

    private fun shown(chapterId: Long) {
        // The page tells again that it shows each time it resumes, as a sheet closes: only a new showing reaches the
        // server.
        val newShowing = opened != chapterId
        // A chapter opened for a comment stays out of the resume: the novel would resume on it rather than where the
        // reader stopped.
        val firstShowing = newShowing && !reading.value.route.visitsComment(chapterId)
        opened = chapterId
        prefetchNext()

        if (!newShowing) return

        write {
            if (firstShowing && marks.progressRepository.open(chapterId) is ApiResult.Error && opened == chapterId) {
                opened = null
            }

            chapterActivity.markRead(chapterId)
        }
    }

    /** A write the reader made goes through even if the reader closes meanwhile, as a position saved on leaving. */
    private fun write(call: suspend () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) { writes.withLock { call() } }
        }
    }

    private enum class ChapterLoad { OPEN, ADJACENT, RETRY }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                container.prepareReader()
                ReaderViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    chapterRepository = container.chapterRepository,
                    marks = container.chapterActivityRepository,
                    preferencesStore = container.preferencesStore,
                    chapterActivity = ChapterActivityRepository(
                        container.notificationRepository,
                        container.passageRepository,
                        container.anchorRepository,
                    ),
                ).apply {
                    viewModelScope.launch {
                        val book = container.novelRepository.cardBook(novelId)
                        reading.update { it.copy(book = book) }
                    }
                }
            }
        }
    }
}
