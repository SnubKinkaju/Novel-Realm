package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.runtime.Composable
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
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
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.withoutStatus
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlin.math.abs

private const val CONNECTION_FAILURE = "Impossible de charger les données. Vérifiez votre connexion et réessayez."

const val FINISHED_PERCENT = 100
const val NO_SAVED_PERCENT = -1

/** The resume position is written again only once the reader has moved at least this many points. */
private const val POSITION_SAVE_STEP = 3

data class ReaderNotice(val id: Long, val message: String)

data class ReaderUiState(
    /** What the reader was opened for, which applies to the chapter it names until the reader shows another. */
    val route: ReaderRoute = ReaderRoute(novelId = 0L, chapterId = 0L),
    val isLoading: Boolean = true,
    /** A neighbour is loading in place of the current chapter, which stays on screen with its bars meanwhile. */
    val loadingAdjacent: Boolean = false,
    val error: String? = null,
    val chapter: ChapterDetailResponse? = null,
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
) {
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

internal fun ApiResult.Error.readerMessage(): String = when (code) {
    null -> withoutStatus(CONNECTION_FAILURE)
    HTTP_UNAUTHORIZED -> "Votre session a expiré. Reconnectez-vous."
    HTTP_FORBIDDEN -> "Vous n’avez pas accès à ce contenu."
    HTTP_NOT_FOUND -> "Ce contenu n’est plus disponible."
    else -> "Le serveur n’a pas pu répondre. Réessayez."
}

@Composable
internal fun readerPhase(uiState: ReaderUiState, onAction: (ReaderAction) -> Unit): NrPhase {
    val error = uiState.error
    val cached = !uiState.chapter?.content.isNullOrBlank()

    return when {
        uiState.isLoading -> NrPhase.Loading(NrSkeletonPattern.Text)
        error != null -> {
            val retry = NrMessageActionSpec("Réessayer", { onAction(ReaderAction.Retry) })

            if (!networkAvailable() && error == CONNECTION_FAILURE) {
                val message = NrMessage("Hors connexion", "Reconnectez-vous pour charger le chapitre.", retry)
                NrPhase.Offline(message, cached)
            } else {
                NrPhase.Error(NrMessage("Chapitre indisponible", error, retry), cached)
            }
        }
        uiState.chapter?.content.isNullOrBlank() -> NrPhase.Empty(NrMessage("Aucun texte", ""))
        else -> NrPhase.Content
    }
}

internal class ReaderProgress(
    private val currentChapter: () -> Long?,
    private val onReadChanged: (Long, Boolean) -> Unit,
    private val progressRepository: ProgressRepository,
    private val write: (suspend () -> Unit) -> Unit,
    private val notice: (String) -> Unit,
) {
    var entries: Map<Long, ChapterProgress> = emptyMap()
    private var finishedChapter: Long? = null
    private var lastSavedPercent = NO_SAVED_PERCENT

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
                notice(result.readerMessage())
            }
        }
    }

    private fun updateProgress(progress: ChapterProgress) {
        entries = entries + (progress.chapterId to progress)
        onReadChanged(progress.chapterId, progress.read)
    }

    private fun savePosition(chapterId: Long, percent: Int) {
        lastSavedPercent = percent
        recordProgress(chapterId) { it.copy(scrollPosition = percent) }
        write { progressRepository.savePosition(chapterId, percent) }
    }

    private fun recordProgress(chapterId: Long, change: (ChapterProgress) -> ChapterProgress) {
        val updated = change(entries[chapterId] ?: ChapterProgress(chapterId = chapterId))

        entries = entries + (chapterId to updated)
        progressRepository.textPositions.recordText(chapterId, updated.scrollPosition)
    }
}

/** The bookmarks of the novel: a tap shows at once, and the server follows however many taps came meanwhile. */
internal class ReaderFavorites(
    private val favoriteRepository: FavoriteRepository,
    private val onFavoriteChanged: (Long, Boolean) -> Unit,
    private val write: (suspend () -> Unit) -> Unit,
    private val notice: (String) -> Unit,
) {
    var ids: Set<Long> = emptySet()
    private val pending = mutableSetOf<Long>()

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
                    notice(result.readerMessage())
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
    if (adjacent) copy(loadingAdjacent = true) else copy(isLoading = true, error = null)
