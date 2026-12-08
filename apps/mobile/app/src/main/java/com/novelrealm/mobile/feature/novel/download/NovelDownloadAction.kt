package com.novelrealm.mobile.feature.novel.download

import com.novelrealm.mobile.core.data.download.DownloadRequest

/** What the novel page asks of its downloads, once its chapters are chosen. */
sealed interface NovelDownloadAction {

    /** [first] puts the chapters at the head of the queue, as Mihon's « Download now ». */
    data class Queue(val request: DownloadRequest, val first: Boolean = false) : NovelDownloadAction

    data class Cancel(val chapterIds: List<Long>) : NovelDownloadAction

    /** Deletes the chapters on the device, and takes the others out of the queue. */
    data class Delete(val chapterIds: List<Long>) : NovelDownloadAction
}
