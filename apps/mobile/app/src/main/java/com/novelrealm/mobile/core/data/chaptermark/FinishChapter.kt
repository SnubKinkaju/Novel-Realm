package com.novelrealm.mobile.core.data.chaptermark

import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapter.ChapterUpdate
import kotlin.time.Clock

/**
 * The reader's only way to finish a chapter: read, and the time it was finished, which the reading calendar counts. A
 * mark made from a list sets the read mark alone, and a chapter finished once keeps its first finish.
 */
class FinishChapter(
    private val chapterRepository: ChapterRepository,
    private val onFinished: () -> Unit = {},
    private val clock: Clock = Clock.System,
) {

    suspend fun await(chapterId: Long) {
        val chapter = chapterRepository.getChapterById(chapterId) ?: return

        if (chapter.read && chapter.finishedAt != null) return

        chapterRepository.update(ChapterUpdate(chapterId) {
            read = true

            if (chapter.finishedAt == null) finishedAt = clock.now()
        })

        // A chapter just finished reaches the server at once, so that its comments unveil.
        onFinished()
    }
}
