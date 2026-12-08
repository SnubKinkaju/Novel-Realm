package com.novelrealm.mobile.feature.novel.download

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.download.ChapterDownloadStatus
import com.novelrealm.mobile.core.data.download.DownloadPhase
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndication
import com.novelrealm.mobile.core.ui.download.ChapterDownloadPhase
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState
import com.novelrealm.mobile.feature.novel.selection.SelectionSummary

/** The download of each chapter of the novel, and whether the app shows only what is downloaded. */
data class NovelDownloadUiState(
    val statuses: Map<Long, ChapterDownloadStatus> = emptyMap(),
    val downloadedOnly: Boolean = false,
) {
    fun statusOf(chapterId: Long): ChapterDownloadStatus = statuses[chapterId] ?: ChapterDownloadStatus.NotDownloaded

    fun isDownloaded(chapterId: Long): Boolean = statuses[chapterId]?.state == DownloadPhase.DOWNLOADED

    /** Downloaded or in the queue: a chapter Mihon does not queue again. */
    fun isTaken(chapterId: Long): Boolean = statusOf(chapterId).state != DownloadPhase.NOT_DOWNLOADED &&
        statusOf(chapterId).state != DownloadPhase.ERROR
}

/** The chapters the list shows, in its order: only the downloaded ones in « Téléchargés uniquement ». */
internal fun NovelDownloadUiState.shownOf(ordered: List<ChapterResponse>): List<ChapterResponse> =
    if (downloadedOnly) ordered.filter { isDownloaded(it.id) } else ordered

internal fun NovelDownloadUiState.indicationOf(chapterId: Long): ChapterDownloadIndication =
    statusOf(chapterId).let { ChapterDownloadIndication(ChapterDownloadPhase.valueOf(it.state.name), it.progress) }

/** The summary of the selection: as Mihon, it downloads what is not on the device and deletes what is. */
internal fun NovelDownloadUiState.summaryOf(page: NovelDetailUiState): SelectionSummary {
    val selected = page.selection.selectedIds

    return page.selectionSummary.copy(
        anyToDownload = selected.any { !isDownloaded(it) },
        anyDownloaded = selected.any { isDownloaded(it) },
    )
}
