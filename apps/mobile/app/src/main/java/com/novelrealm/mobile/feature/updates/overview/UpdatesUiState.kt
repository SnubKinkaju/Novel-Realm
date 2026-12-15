// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.updates.overview

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.UpdateEntryResponse
import com.novelrealm.mobile.core.data.download.ChapterDownloadStatus
import com.novelrealm.mobile.core.data.download.DownloadPhase
import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndication
import com.novelrealm.mobile.core.ui.download.ChapterDownloadPhase
import com.novelrealm.mobile.feature.updates.rows.UpdatesItem
import com.novelrealm.mobile.feature.updates.rows.UpdatesItemsInput
import com.novelrealm.mobile.feature.updates.rows.updatesItems
import java.time.ZoneId
import java.util.UUID

data class UpdatesUiState(
    /** Null until the first answer of the server. */
    val entries: List<UpdateEntryResponse>? = null,
    val error: UiText? = null,
    val refreshing: Boolean = false,
    val statuses: Map<Long, ChapterDownloadStatus> = emptyMap(),
    /** Mihon's « Téléchargés uniquement » keeps only the downloaded chapters here too. */
    val downloadedOnly: Boolean = false,
    val selection: Set<Long> = emptySet(),
    /** The rows the list draws, built from the fields above off the main thread. */
    val items: List<UpdatesItem> = emptyList(),
    /** A refresh that failed while updates were shown says so here, as Mihon's snackbar. */
    val notices: List<NrNotice> = emptyList(),
) {
    val isLoading: Boolean get() = entries == null && error == null

    val visible: List<UpdateEntryResponse> by lazy { entries.orEmpty().filter { !downloadedOnly || isDownloaded(it) } }

    val selected: List<UpdateEntryResponse> get() = visible.filter { it.chapterId in selection }

    val selectionActive: Boolean get() = selection.isNotEmpty()

    fun isDownloaded(entry: UpdateEntryResponse): Boolean = statusOf(entry).state == DownloadPhase.DOWNLOADED

    fun statusOf(entry: UpdateEntryResponse): ChapterDownloadStatus =
        statuses[entry.chapterId] ?: ChapterDownloadStatus.NotDownloaded

    fun indicationOf(entry: UpdateEntryResponse): ChapterDownloadIndication = statusOf(entry).let {
        ChapterDownloadIndication(ChapterDownloadPhase.valueOf(it.state.name), it.progress)
    }
}

/** A retry shows the loading screen again, and a pull its indicator, instead of the error that came before. */
internal fun UpdatesUiState.reloading(pull: Boolean) = copy(error = null, refreshing = pull && entries != null)

internal fun UpdatesUiState.loaded(updates: List<UpdateEntryResponse>): UpdatesUiState {
    val ids = updates.map { it.chapterId }.toSet()

    return copy(entries = updates, error = null, refreshing = false, selection = selection intersect ids)
}

/** With updates on screen they stay, and the failure shows in a snackbar; without, it takes the screen. */
internal fun UpdatesUiState.failed(message: UiText) = if (entries == null) copy(error = message, refreshing = false)
    else copy(refreshing = false, notices = notices + NrNotice(UUID.randomUUID().toString(), message))

/** The rows of this state, or [previous] itself when they did not change, so the list is left alone. */
internal fun UpdatesUiState.withItems(previous: List<UpdatesItem>, zone: ZoneId): UpdatesUiState {
    val built = updatesItems(UpdatesItemsInput(visible, selection, ::indicationOf), zone)

    return copy(items = if (built == previous) previous else built)
}

/** What Mihon's bottom action menu offers for the selected updates. */
data class UpdatesSelectionSummary(
    val bookmark: Boolean,
    val removeBookmark: Boolean,
    val markRead: Boolean,
    val markUnread: Boolean,
    val download: Boolean,
    val delete: Boolean,
)

fun UpdatesUiState.selectionSummary(): UpdatesSelectionSummary {
    val chosen = selected

    return UpdatesSelectionSummary(
        bookmark = chosen.any { !it.bookmarked },
        removeBookmark = chosen.isNotEmpty() && chosen.all { it.bookmarked },
        markRead = chosen.any { !it.read },
        markUnread = chosen.any { it.read || it.scrollPosition > 0 },
        download = chosen.any { !isDownloaded(it) },
        delete = chosen.any { isDownloaded(it) },
    )
}

/** The chapter of an update, as the queue of downloads takes it. */
fun UpdateEntryResponse.toChapter() = ChapterResponse(id = chapterId, novelId = novelId,
    chapterNumber = chapterNumber, title = chapterTitle, createdAt = publishedAt,
    editionId = ChapterFiles.legacyEditionId(novelId), address = null, publishedAt = null)
