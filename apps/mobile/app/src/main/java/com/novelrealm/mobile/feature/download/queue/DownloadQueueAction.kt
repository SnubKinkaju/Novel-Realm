package com.novelrealm.mobile.feature.download.queue

sealed interface DownloadQueueAction {
    data object Pause : DownloadQueueAction
    data object Resume : DownloadQueueAction
    data object CancelAll : DownloadQueueAction
    data class Cancel(val chapterId: Long) : DownloadQueueAction
    data class CancelSeries(val novelId: Long) : DownloadQueueAction
    data class Move(val chapterId: Long, val toTop: Boolean) : DownloadQueueAction
    data class MoveSeries(val novelId: Long, val toTop: Boolean) : DownloadQueueAction

    /** The order of the queue a drag leaves, as the ids of its chapters. */
    data class Reorder(val chapterIds: List<Long>) : DownloadQueueAction
    data class Sort(val sort: QueueSort) : DownloadQueueAction
}
