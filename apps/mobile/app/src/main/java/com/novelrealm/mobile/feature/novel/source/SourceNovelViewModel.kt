package com.novelrealm.mobile.feature.novel.source

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import com.novelrealm.mobile.core.data.sheetreport.SheetFirstUseRepository
import com.novelrealm.mobile.core.data.sheetreport.SheetReport
import com.novelrealm.mobile.core.data.source.browse.coverHeaders
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.novel.EMPTY_MEMO
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SourceNovelRepository
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode
import java.util.UUID
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private const val HTTP_TOO_MANY_REQUESTS = 429

/**
 * A novel read on its site, as Mihon's page of a manga it does not keep yet: its details and its chapters come from
 * the source, side by side. A chapter opened or marked, the library and the rating are its first uses, which need the
 * novel on the server: they report it first, and the page of the server's novel, fetched meanwhile, takes this one's
 * place. A chapter tapped always opens: in the reader once the server gives its id, else on its site in the WebView.
 * Its text is read from the site from the tap, beside the report, and the reader opens over the page of the server's
 * novel as soon as the report answers, which that page loads when the member comes back to it. A tap before the site
 * answered waits for it. A novel the server knows already gives its place at once.
 */
class SourceNovelViewModel(
    private val sourceNovelRepository: SourceNovelRepository,
    private val firstUse: SheetFirstUseRepository,
    gestures: ChapterGestureStore,
    saved: SavedStateHandle,
) : ViewModel() {
    private val route = saved.toRoute<SourceNovelRoute>()
    private val listed = SNovel(route.url, route.title, route.thumbnailUrl, memo = memoOf(route.memo))
    private val state = MutableStateFlow(SourceNovelUiState(listed, swipes = ChapterSwipeMode.stored(gestures.read())))
    val uiState: StateFlow<SourceNovelUiState> = state.asStateFlow()
    private var source: CatalogueSource? = null

    /** The sheet once reported, which the next action of the page does not report again. */
    private var reported: ReportedSheet? = null

    /** The chapter the member tapped last while it waits to open, and its text read from the site since the tap. */
    private var tapped: TappedChapter? = null

    private val listedChapters = ListedChapters(sourceNovelRepository, firstUse, { source }) { state.value.chapters }

    init {
        viewModelScope.launch { open() }
        viewModelScope.launch {
            firstUse.known(route.sourceId, route.url)?.let { handOver(SourceNovelHandover(it.novelId)) }
        }
    }

    fun onAction(action: SourceNovelAction) {
        when (action) {
            SourceNovelAction.Retry -> load()
            is SourceNovelAction.OpenChapter -> openChapter(action.url)
            is SourceNovelAction.MarkChapter -> use { sheet -> mark(sheet, action) }
            SourceNovelAction.AddToLibrary -> chooseShelves()
            is SourceNovelAction.ChooseShelves -> {
                state.update { it.copy(shelfChoices = null) }
                use { sheet -> addToLibrary(sheet, action.ids) }
            }
            SourceNovelAction.DismissShelves -> state.update { it.copy(shelfChoices = null) }
            SourceNovelAction.Rate, is SourceNovelAction.AskServerPage -> use { sheet -> action.handover(sheet) }
            SourceNovelAction.SitePageOpened -> state.update { it.copy(sitePage = null) }
            is SourceNovelAction.NoticeShown ->
                state.update { current -> current.copy(notices = current.notices.filterNot { it.id == action.id }) }
        }
    }

    private suspend fun open() {
        val found = sourceNovelRepository.source(route.sourceId)

        if (found == null) {
            state.update { it.copy(missing = true, detailsLoading = false, chaptersLoading = false) }

            return
        }

        source = found
        state.update {
            it.copy(sourceName = found.name, webUrl = sourceNovelRepository.novelUrl(found, it.novel),
                coverHeaders = found.coverHeaders())
        }

        load()
    }

    private fun load() {
        val reading = source ?: return
        val novel = state.value.novel

        state.update {
            it.copy(detailsLoading = true, detailsError = null, chaptersLoading = true, chaptersError = null)
        }

        viewModelScope.launch {
            sourceNovelRepository.details(reading, novel).fold(
                { details -> state.update { it.copy(novel = details.copy(url = novel.url), detailsLoading = false) } },
                { error -> state.update { it.copy(detailsError = error, detailsLoading = false) } },
            )
        }

        viewModelScope.launch {
            sourceNovelRepository.chapters(reading, novel).fold(
                { chapters -> state.update { it.copy(chapters = chapters, chaptersLoading = false) } },
                { error -> state.update { it.copy(chaptersError = error, chaptersLoading = false) } },
            )
        }
    }

    private fun chooseShelves() {
        if (!state.value.reportable) return

        viewModelScope.launch {
            when (val choices = firstUse.shelving.choices()) {
                is ApiResult.Error -> state.update { it.copy(notices = it.notices + notice(choices.toUiText())) }
                is ApiResult.Success -> if (choices.data.needsPicker) {
                    state.update { it.copy(shelfChoices = choices.data) }
                } else {
                    use { sheet -> addToLibrary(sheet, listOfNotNull(choices.data.defaultId)) }
                }
            }
        }
    }

    private suspend fun addToLibrary(sheet: ReportedSheet, shelves: List<Long>): SourceNovelHandover? =
        when (val added = firstUse.shelving.add(sheet, shelves)) {
            is ApiResult.Success -> SourceNovelHandover(sheet.novelId)
            is ApiResult.Error -> {
                state.update { current -> current.copy(notices = current.notices + notice(added.toUiText())) }
                null
            }
        }

    private suspend fun mark(sheet: ReportedSheet, action: SourceNovelAction.MarkChapter): SourceNovelHandover {
        sheet.chapterIdOf(action.url)?.let { chapterId -> firstUse.mark(sheet, chapterId, action.bookmark) }

        return SourceNovelHandover(sheet.novelId)
    }

    /**
     * The reader opens the chapter at [url] once the server gives its id; when it gives none, as for a chapter the
     * ingestion of the server has not stored yet, or when no report reached it, the page of the chapter on its site
     * opens in the WebView. Its text is read from the site from now on. A tap while the site still answers waits for
     * it; a tap while a chapter waits to open replaces it, and the last one opens.
     */
    private fun openChapter(url: String) {
        val waiting = tapped != null

        if (!waiting && (state.value.reporting || state.value.missing)) return

        tapped?.text?.cancel()
        tapped = TappedChapter(url, listedChapters.readAhead(url))

        if (waiting) return

        state.update { it.copy(reporting = true) }
        viewModelScope.launch {
            val answered = state.first { !it.detailsLoading && !it.chaptersLoading }.siteAnswered
            val unreported = { state.update { it.copy(sitePage = listedChapters.sitePage(tapped?.url)) } }

            if (answered) {
                tapped = tapped?.let(listedChapters::reading)
                proceed(state.value, unreported) { listedChapters.handover(it, tapped) }
            } else {
                state.update { it.copy(reporting = false) }
            }

            if (state.value.handover == null) tapped?.text?.cancel()
            tapped = null
        }
    }

    /**
     * Reports the sheet unless this page did already, then does [then] with the server's novel; the page of that novel
     * takes this one's place when [then] gives it.
     */
    private fun use(then: suspend (ReportedSheet) -> SourceNovelHandover?) {
        val current = state.value

        if (!current.reportable || source == null) return

        state.update { it.copy(reporting = true) }
        viewModelScope.launch { proceed(current, then = then) }
    }

    /** The report of [use], built from [current]; a report that does not reach the server does [unreported]. */
    private suspend fun proceed(
        current: SourceNovelUiState,
        unreported: () -> Unit = {},
        then: suspend (ReportedSheet) -> SourceNovelHandover?,
    ) {
        val reading = source ?: return
        val sheet = reported ?: report(reading, current)
        val handover = sheet?.let { then(it) }

        if (sheet == null) unreported()

        if (handover == null) state.update { it.copy(reporting = false) } else handOver(handover)
    }

    private suspend fun report(reading: CatalogueSource, current: SourceNovelUiState): ReportedSheet? {
        val sheet = sourceNovelRepository.sheet(reading, current.novel, current.chapters)
        val report = sheet?.let { firstUse.report(route.sourceId, it) }
        val failure = when (report) {
            null -> UiText.Resource(R.string.error_api_source_unknown)
            is SheetReport.Reported -> null
            is SheetReport.Waiting -> report.error.waitingText()
            is SheetReport.Refused -> report.error.toUiText()
        }

        failure?.let { message -> state.update { it.copy(notices = it.notices + notice(message)) } }

        return (report as? SheetReport.Reported)?.sheet?.also { reported = it }
    }

    /**
     * The page of the server's novel is made ready when it shows at once; under the reader, the review or the WebView,
     * it loads when the member comes back to it, and they open without waiting for it.
     */
    private suspend fun handOver(handover: SourceNovelHandover) {
        if (state.value.handover != null) return

        val covered = handover.chapterId != null || handover.sitePage != null || handover.rate

        if (!covered) firstUse.prepare(handover.novelId)
        state.update { it.copy(reporting = false, handover = it.handover ?: handover) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = appContainer()

                SourceNovelViewModel(app.sourceNovelRepository, app.sheetFirstUse, app.chapterGestureStore,
                    createSavedStateHandle())
            }
        }
    }
}

/** The page of the server's novel the rating or the bar opens: the editor of the review, or what the bar asked. */
private fun SourceNovelAction.handover(sheet: ReportedSheet) = SourceNovelHandover(sheet.novelId,
    rate = this == SourceNovelAction.Rate, request = (this as? SourceNovelAction.AskServerPage)?.request)

/** A report kept for later says so, unless the server asked to wait, which says how long. */
private fun ApiResult.Error.waitingText(): UiText =
    if (code == HTTP_TOO_MANY_REQUESTS) toUiText() else UiText.Resource(R.string.common_report_waiting_message)

private fun memoOf(json: String?): JsonObject = json?.let {
    try {
        Json.parseToJsonElement(it) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
} ?: EMPTY_MEMO

private fun notice(message: UiText) = NrNotice(UUID.randomUUID().toString(), message)

/** A chapter tapped at [url], and its [text] being read from the site since the tap; null without a source. */
private class TappedChapter(val url: String, val text: Deferred<String?>?)

/** The chapters the site of the page listed, which a tap reads on that site, opens in the reader or in the WebView. */
private class ListedChapters(
    private val repository: SourceNovelRepository,
    private val firstUse: SheetFirstUseRepository,
    private val source: () -> CatalogueSource?,
    private val chapters: () -> List<SChapter>,
) {
    fun chapter(url: String?): SChapter? = chapters().firstOrNull { it.url == url }

    fun readAhead(url: String): Deferred<String?>? = source()?.let { reading ->
        chapter(url)?.let { repository.readAhead(reading, it) }
    }

    /** The chapter tapped before its source was found, its text read from now on. */
    fun reading(tapped: TappedChapter): TappedChapter =
        if (tapped.text != null) tapped else TappedChapter(tapped.url, readAhead(tapped.url))

    /** The reader over the page of the server's novel, or the page of the chapter on its site when it has no id. */
    fun handover(sheet: ReportedSheet, opening: TappedChapter?): SourceNovelHandover {
        val chapterId = chapter(opening?.url)?.let { firstUse.openFirst(sheet, it, opening?.text) }

        return SourceNovelHandover(sheet.novelId, chapterId,
            sitePage = sitePage(opening?.url).takeIf { chapterId == null })
    }

    fun sitePage(url: String?): SitePage? {
        val reading = source()
        val chapter = chapter(url)

        return if (reading == null || chapter == null) null
            else repository.chapterUrl(reading, chapter)?.let { SitePage(it, chapter.name) }
    }
}
