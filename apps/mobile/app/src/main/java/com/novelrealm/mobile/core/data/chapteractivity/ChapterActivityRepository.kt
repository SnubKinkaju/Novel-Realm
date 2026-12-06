package com.novelrealm.mobile.core.data.chapteractivity

import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.withTimeoutOrNull

/** How long a chapter whose text is ready waits for the marks under its paragraphs, fetched alongside it. */
private const val MARKS_WAIT_MILLIS = 250L

/**
 * What other readers left on the chapter being read: the marks under its paragraphs, fetched alongside its text, and
 * the notifications about it, read once it shows.
 */
class ChapterActivityRepository(
    private val notifications: NotificationRepository,
    private val passages: PassageRepository,
) {

    /** Starts fetching the marks of a chapter being opened, alongside its text. */
    fun requestMarks(chapterId: Long, scope: CoroutineScope): Deferred<*> =
        passages.activities.request(chapterId, scope)

    /**
     * Marks drawn after the text would push down every line below them, so the text waits a moment for those that are
     * not in memory yet. Those in memory are drawn at once, and the panel of the text replaces them when the request
     * answers. Nothing waits when the [reader] shows no marks.
     */
    suspend fun awaitMarks(chapterId: Long, marks: Deferred<*>, reader: ReaderPreferences) {
        val drawn = reader.inTextComments || reader.inTextReactions

        if (drawn && passages.activities.cached(chapterId) == null) {
            withTimeoutOrNull(MARKS_WAIT_MILLIS) { marks.await() }
        }
    }

    suspend fun prefetchMarks(chapterId: Long) {
        passages.activities.prefetch(chapterId)
    }

    suspend fun markRead(chapterId: Long) {
        notifications.markChapterRead(chapterId)
    }
}
