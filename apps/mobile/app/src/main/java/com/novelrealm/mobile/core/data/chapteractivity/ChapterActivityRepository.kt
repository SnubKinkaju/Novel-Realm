package com.novelrealm.mobile.core.data.chapteractivity

import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

/** How long a chapter whose text is ready waits for the marks under its paragraphs, fetched alongside it. */
private const val MARKS_WAIT_MILLIS = 250L

/**
 * How long a chapter whose text is ready waits for where the passage it opens on was written: past it, the chapter
 * shows on the paragraph the route names.
 */
private const val ANCHOR_WAIT_MILLIS = 1_000L

/**
 * What other readers left on the chapter being read: the marks under its paragraphs, fetched alongside its text and
 * placed by the hashes of its paragraphs, the passage a notification or a comment opens it on, and the notifications
 * about it, read once it shows.
 */
class ChapterActivityRepository(
    private val notifications: NotificationRepository,
    private val passages: PassageRepository,
    private val anchors: AnchorRepository,
) {

    /** Starts fetching the marks of a chapter being opened, alongside its text. */
    fun requestMarks(chapterId: Long, scope: CoroutineScope): Deferred<*> =
        passages.activities.request(chapterId, scope)

    /**
     * Starts fetching where the passage comment [annotationId] the chapter opens on was written, alongside its text.
     * Null when the server does not say, as for a spoiler the member keeps hidden: the index of the route serves then.
     */
    fun requestAnchor(annotationId: Long, scope: CoroutineScope): Deferred<StoredAnchor?> =
        scope.async { anchors.annotation(annotationId).dataOrNull()?.let(StoredAnchor::of) }

    /**
     * The hashes of the paragraphs of [chapter], which its marks are placed by, and where the passage [target] it opens
     * on lands. Those of a chapter prepared ahead are in memory, and come without suspending. A text that is ready
     * waits [ANCHOR_WAIT_MILLIS] at most for the target, which is then given up, as when the server does not say.
     */
    suspend fun place(chapter: ChapterText, target: Deferred<StoredAnchor?>?): PlacedChapter {
        val placed = anchors.anchorsOf(chapter.id, chapter.content)
        val anchor = target?.let { request ->
            withTimeoutOrNull(ANCHOR_WAIT_MILLIS) { request.await() }.also { if (it == null) request.cancel() }
        }

        return PlacedChapter(placed, anchor?.let(placed::land))
    }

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

    suspend fun markRead(chapterId: Long) {
        notifications.markChapterRead(chapterId)
    }
}
