package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.anchor.ChapterAnchors
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.chapteractivity.PassageLanding
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.ServerUnavailable
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.novel.chapterDisplayTitle
import com.novelrealm.mobile.feature.reader.failure.ReaderSiteFailure
import com.novelrealm.mobile.feature.reader.failure.siteFailurePhase
import com.novelrealm.mobile.feature.reader.page.PassageFocus
import com.novelrealm.mobile.feature.reader.passage.social.MovedPassage
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import kotlin.math.abs

const val FINISHED_PERCENT = 100
const val NO_SAVED_PERCENT = -1

/** The resume position is written again only once the reader has moved at least this many points. */
private const val POSITION_SAVE_STEP = 3

data class ReaderNotice(val id: Long, val message: UiText)

data class ReaderUiState(
    /** What the reader was opened for, which applies to the chapter it names until the reader shows another. */
    val route: ReaderRoute = ReaderRoute(novelId = 0L, chapterId = 0L),
    val isLoading: Boolean = true,
    /** A neighbour is loading in place of the current chapter, which stays on screen with its bars meanwhile. */
    val loadingAdjacent: Boolean = false,
    val error: UiText? = null,
    /** Why the site of the chapter gave no text, when it was the site that failed. */
    val siteFailure: ReaderSiteFailure? = null,
    val chapter: ChapterText? = null,
    val book: NovelDetailResponse? = null,
    val chapters: List<ChapterResponse> = emptyList(),
    /** The resume position to restore, as a percentage; 0 once the chapter is read. */
    val initialPercent: Int = 0,
    /**
     * Whether [initialPercent] is a share of the text, as the reader saves it now, rather than of the pixels of the
     * page, as it saved it before reading a chapter as a list of paragraphs.
     */
    val initialPercentCountsText: Boolean = true,
    val isFavorite: Boolean = false,
    val notices: List<ReaderNotice> = emptyList(),
    val isRead: Boolean = false,
    val previousChapter: ChapterResponse? = null,
    val nextChapter: ChapterResponse? = null,
    val preferences: ReaderPreferences = ReaderPreferences.DEFAULT,
    /** The hashes of the paragraphs of [chapter], which what the member quotes is anchored by. */
    val anchors: ChapterAnchors? = null,
    /** Where the passage the route opens [chapter] on landed, once placed by its anchor. */
    val passage: PassageLanding? = null,
) {
    /**
     * The passage the page brings into view, and the comment of it to show: where its anchor landed, else the index
     * the route names. A passage gone from the text opens its thread apart, with the excerpt its comment kept.
     */
    fun passageFocus(): PassageFocus {
        if (chapter?.id != route.chapterId) return PassageFocus()

        return when (val landing = passage) {
            is PassageLanding.Found -> PassageFocus(landing.block, route.commentId, landed = landing.anchor)
            is PassageLanding.Moved -> PassageFocus(NO_BLOCK, route.commentId, landing.anchor.moved())
            null -> PassageFocus(route.block, route.commentId)
        }
    }

    fun cardPassage(text: String): CardPassage? = chapter?.let {
        CardPassage(
            text,
            it.novelId,
            book?.title.orEmpty(),
            book?.coverImageUrl,
            it.chapterNumber,
            it.title,
            book?.author,
        )
    }

    val hasPrevious: Boolean get() = previousChapter != null

    val hasNext: Boolean get() = nextChapter != null

    fun withChapters(ordered: List<ChapterResponse>): ReaderUiState = copy(chapters = ordered).withNeighbours()

    /** Without the chapter list both neighbours stay null, which disables the arrows and the swipe. */
    fun withNeighbours(): ReaderUiState {
        val index = chapters.indexOfFirst { it.id == chapter?.id }.takeIf { it >= 0 }

        return copy(
            previousChapter = index?.let { chapters.getOrNull(it - 1) },
            nextChapter = index?.let { chapters.getOrNull(it + 1) },
        )
    }

    /** The rank of the current chapter in the novel, from 1; 0 when unknown. */
    val position: Int get() = chapters.indexOfFirst { it.id == chapter?.id } + 1
}

internal val ChapterText.displayTitle: UiText get() = chapterDisplayTitle(title, chapterNumber)

/** A hyphen between two letters, after which a heading may break. */
private val HYPHEN_IN_WORD = Regex("""(?<=\p{L})-(?=\p{L})""")

/**
 * The heading [title] with a break allowed after each hyphen of a compound word, which Android's line breaker does not
 * offer by itself: « Two-Hundred-and-Seventy-Seven » wraps at a hyphen rather than inside « Seven ».
 */
internal fun breakableHeading(title: String): String = title.replace(HYPHEN_IN_WORD, "-\u200B")

fun isChapterFinished(percent: Int): Boolean = percent >= FINISHED_PERCENT

fun shouldSavePosition(percent: Int, lastSavedPercent: Int): Boolean {
    if (percent == lastSavedPercent) return false

    val firstSave = lastSavedPercent == NO_SAVED_PERCENT
    val movedEnough = abs(percent - lastSavedPercent) >= POSITION_SAVE_STEP

    return firstSave || movedEnough || isChapterFinished(percent)
}

fun resumePercent(progress: ChapterProgress?): Int =
    progress?.scrollPosition?.takeIf { !progress.read && it in 1 until FINISHED_PERCENT } ?: 0

/** Where a chapter opens: at its top when the route asks for it, at the position [saved] for it otherwise. */
internal fun ReaderRoute.openingPercent(chapterId: Long, saved: Map<Long, ChapterProgress>): Int =
    if (fromTop && chapterId == this.chapterId) 0 else resumePercent(saved[chapterId])

@Composable
internal fun readerPhase(uiState: ReaderUiState, onAction: (ReaderAction) -> Unit): NrPhase {
    val error = uiState.error
    val siteFailure = uiState.siteFailure
    val cached = !uiState.chapter?.content.isNullOrBlank()

    return when {
        uiState.isLoading -> NrPhase.Loading(NrSkeletonPattern.Text)
        siteFailure != null -> siteFailurePhase(siteFailure, cached, { onAction(ReaderAction.Retry) }) { url ->
            onAction(ReaderAction.OpenWebView(url))
        }

        error != null -> {
            val retry = NrMessageActionSpec(stringResource(R.string.common_retry), { onAction(ReaderAction.Retry) })

            if (!networkAvailable() && error == UiText.Resource(R.string.error_network_unreachable_message)) {
                val message = NrMessage(stringResource(R.string.reader_phase_offline_title),
                    stringResource(R.string.reader_phase_offline_message), retry)
                NrPhase.Offline(message, cached)
            } else {
                NrPhase.Error(
                    NrMessage(stringResource(R.string.reader_phase_unavailable_title), error.resolve(), retry),
                    cached,
                )
            }
        }
        uiState.chapter?.content.isNullOrBlank() ->
            NrPhase.Empty(NrMessage(stringResource(R.string.reader_phase_empty_title), ""))
        else -> NrPhase.Content
    }
}

/**
 * The progress of the chapters of the novel, which the reader changes as it goes: each change is [onRecorded] at once,
 * and sent to the server behind it.
 */
internal class ReaderProgress(
    private val currentChapter: () -> Long?,
    private val onRecorded: (ChapterProgress) -> Unit,
    private val progressRepository: ProgressRepository,
    private val write: (suspend () -> Unit) -> Unit,
    private val notice: (UiText) -> Unit,
) {
    var entries: Map<Long, ChapterProgress> = emptyMap()
        private set
    private var finishedChapter: Long? = null
    private var lastSavedPercent = NO_SAVED_PERCENT

    /** The chapters whose progress the reader changed since it opened, which a list fetched meanwhile predates. */
    private val changed = mutableSetOf<Long>()

    /** Takes the progress the server or the memory of the app gives, but for the chapters the reader changed. */
    fun adopt(known: Map<Long, ChapterProgress>) {
        entries = known + entries.filterKeys { it in changed }
    }

    fun beginChapter(id: Long) {
        lastSavedPercent = NO_SAVED_PERCENT

        if (finishedChapter == id) finishedChapter = null
    }

    fun recordScroll(percent: Int, chapterId: Long? = null) {
        val activeId = currentChapter() ?: return

        if (finishedChapter == activeId || (chapterId != null && chapterId != activeId)) return

        if (isChapterFinished(percent)) {
            finish(activeId)
        } else if (shouldSavePosition(percent, lastSavedPercent)) {
            savePosition(activeId, percent)
        }
    }

    fun onScroll(action: ReaderAction.ScrollPercent) {
        if (!action.leaving) {
            recordScroll(action.percent, action.chapterId)

            return
        }

        val id = action.chapterId ?: return
        val saved = entries[id]?.scrollPosition

        if (saved != action.percent && finishedChapter != id) {
            recordProgress(id) { it.copy(scrollPosition = action.percent) }
            write { progressRepository.savePosition(id, action.percent) }
        }
    }

    /** Whether the position saved for [chapterId] counts characters, as the reader writes it now. */
    fun countsText(chapterId: Long): Boolean = resumePercent(entries[chapterId]).let { percent ->
        percent == 0 || progressRepository.textPositions.countsText(chapterId, percent)
    }

    private fun finish(id: Long) {
        val previous = entries[id] ?: ChapterProgress(id)
        finishedChapter = id
        progressRepository.textPositions.forget(id)
        updateProgress(previous.copy(read = true, scrollPosition = FINISHED_PERCENT))
        write {
            val result = progressRepository.finish(id)

            if (result is ApiResult.Error) {
                if (finishedChapter == id) finishedChapter = null
                updateProgress(previous)
                notice(result.toUiText(ServerUnavailable))
            }
        }
    }

    private fun updateProgress(progress: ChapterProgress) {
        changed += progress.chapterId
        entries = entries + (progress.chapterId to progress)
        onRecorded(progress)
    }

    private fun savePosition(chapterId: Long, percent: Int) {
        lastSavedPercent = percent
        recordProgress(chapterId) { it.copy(scrollPosition = percent) }
        write { progressRepository.savePosition(chapterId, percent) }
    }

    private fun recordProgress(chapterId: Long, change: (ChapterProgress) -> ChapterProgress) {
        val updated = change(entries[chapterId] ?: ChapterProgress(chapterId = chapterId))

        changed += chapterId
        entries = entries + (chapterId to updated)
        progressRepository.textPositions.recordText(chapterId, updated.scrollPosition)
        onRecorded(updated)
    }
}

/** The bookmarks of the novel: a tap shows at once, and the server follows however many taps came meanwhile. */
internal class ReaderFavorites(
    private val favoriteRepository: FavoriteRepository,
    private val onFavoriteChanged: (Long, Boolean) -> Unit,
    private val write: (suspend () -> Unit) -> Unit,
    private val notice: (UiText) -> Unit,
) {
    var ids: Set<Long> = emptySet()
        private set
    private val pending = mutableSetOf<Long>()

    /** Takes the bookmarks the server or the memory of the app gives, but those a tap is still sending. */
    fun adopt(known: Set<Long>) {
        ids = known.filterNot { it in pending }.toSet() + ids.filter { it in pending }
    }

    fun set(id: Long, favorite: Boolean) {
        update(id, favorite)

        if (pending.add(id)) write {
            sync(id, initiallySaved = !favorite)
            pending.remove(id)
        }
    }

    private suspend fun sync(id: Long, initiallySaved: Boolean) {
        var saved = initiallySaved

        while ((id in ids) != saved) {
            val result = if (saved) favoriteRepository.remove(id) else favoriteRepository.add(id)

            if (result is ApiResult.Error) {
                if ((id in ids) != saved) {
                    update(id, saved)
                    notice(result.toUiText(ServerUnavailable))
                }

                return
            }

            saved = !saved
        }
    }

    private fun update(id: Long, favorite: Boolean) {
        ids = if (favorite) ids + id else ids - id
        onFavoriteChanged(id, favorite)
    }
}

internal fun ReaderUiState.loading(adjacent: Boolean): ReaderUiState =
    if (adjacent) copy(loadingAdjacent = true) else copy(isLoading = true, error = null, siteFailure = null)

private fun StoredAnchor.moved(): MovedPassage = MovedPassage(listOf(this), excerpt)
