// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.download

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.download.DownloadRequest
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState

private const val FEW_CHAPTERS = 5
private const val MANY_CHAPTERS = 10

/** The choices of the download menu of the top bar, as Mihon's DownloadAction. */
enum class DownloadAmount(val label: UiText, val count: Int? = null) {
    NEXT_1(UiText.Plural(R.plurals.novel_download_next_chapters_count, 1), 1),
    NEXT_5(UiText.Plural(R.plurals.novel_download_next_chapters_count, FEW_CHAPTERS), FEW_CHAPTERS),
    NEXT_10(UiText.Plural(R.plurals.novel_download_next_chapters_count, MANY_CHAPTERS), MANY_CHAPTERS),
    CUSTOM(UiText.Resource(R.string.novel_download_custom_label)),
    UNREAD(UiText.Resource(R.string.novel_download_unread_label)),
    ALL(UiText.Resource(R.string.novel_download_all_label)),
}

/** What the page asks to download or delete, before its chapters are chosen from what the page shows. */
sealed interface ChapterDownloadRequest {

    /** [count] is the number the custom choice asks for; the other choices carry their own. */
    data class Amount(val amount: DownloadAmount, val count: Int = 0) : ChapterDownloadRequest

    data class Row(val chapterId: Long, val tap: ChapterDownloadTap) : ChapterDownloadRequest

    data object Selected : ChapterDownloadRequest

    data object DeleteSelected : ChapterDownloadRequest
}

/** The chapters a request means for this page, as Mihon chooses them; null when there is nothing to do. */
internal fun ChapterDownloadRequest.resolve(page: NovelDetailUiState, downloads: NovelDownloadUiState):
    NovelDownloadAction? = when (this) {
    is ChapterDownloadRequest.Amount -> page.queue(page.downloadTargets(this, downloads))
    is ChapterDownloadRequest.Row -> when (tap) {
        ChapterDownloadTap.START -> page.queue(page.chapters.filter { it.id == chapterId })
        ChapterDownloadTap.START_NOW -> page.queue(page.chapters.filter { it.id == chapterId }, first = true)
        ChapterDownloadTap.CANCEL -> NovelDownloadAction.Cancel(listOf(chapterId))
        ChapterDownloadTap.DELETE -> NovelDownloadAction.Delete(listOf(chapterId))
    }
    ChapterDownloadRequest.Selected ->
        page.queue(page.chapters.filter { it.id in page.selection.selectedIds && !downloads.isTaken(it.id) })
    ChapterDownloadRequest.DeleteSelected -> page.selection.selectedIds
        .filter { downloads.isDownloaded(it) }
        .takeIf { it.isNotEmpty() }
        ?.let { NovelDownloadAction.Delete(it) }
}

/** The next unread chapters in the order of their numbers, leaving out those downloaded or queued already. */
internal fun NovelDetailUiState.downloadTargets(request: ChapterDownloadRequest.Amount,
    downloads: NovelDownloadUiState): List<ChapterResponse> {
    val free = chapters.filterNot { downloads.isTaken(it.id) }
    val unread = free.filterNot { isRead(it.id) }

    return when (request.amount) {
        DownloadAmount.UNREAD -> unread
        DownloadAmount.ALL -> free
        DownloadAmount.CUSTOM -> unread.take(request.count)
        else -> unread.take(request.amount.count ?: 0)
    }
}

private fun NovelDetailUiState.queue(chapters: List<ChapterResponse>, first: Boolean = false): NovelDownloadAction? {
    val book = novel ?: return null

    return if (chapters.isEmpty()) null else NovelDownloadAction.Queue(DownloadRequest(book, chapters), first)
}

/** The actions of the selection bar end the selection, as Mihon's do. */
internal val ChapterDownloadRequest.endsSelection: Boolean
    get() = this == ChapterDownloadRequest.Selected || this == ChapterDownloadRequest.DeleteSelected
