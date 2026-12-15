package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.model.ChapterListViewResponse
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.mobile.core.data.catalog.RecentEntries
import com.novelrealm.mobile.core.data.session.SessionScoped
import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** As many as the chapter lists the chapter repository keeps, so that a page opened again finds both. */
private const val REMEMBERED_NOVELS = 4

/** How long the marks fetched for a novel stand in for the server's, while this device writes its own into them. */
private const val MARKS_FRESH_MILLIS = 60_000L

data class ChapterActivity(
    val progress: Map<Long, ChapterProgress>?,
    val bookmarks: Set<Long>?,
)

/** What the page of a novel last showed of the member's reading: its marks, where to resume, and the saved view. */
data class NovelReadingShown(
    val progress: Map<Long, ChapterProgress>,
    val bookmarks: Set<Long>,
    val resume: NovelResumeResponse?,
    val view: ChapterListViewResponse?,
)

/** The marks of a novel as last fetched, at [fetchedAt], with what this device wrote since, at [version]. */
private data class KeptMarks(
    val progress: Map<Long, ChapterProgress>,
    val bookmarks: Set<Long>,
    val fetchedAt: Long,
    val version: Long,
)

/**
 * The marks of the novels last opened, read and bookmarked chapters and positions, kept per novel as Mihon keeps them
 * in its database: the page of the novel and the reader read them from here, and write what the member does into them,
 * so that the reader opens on its position without asking the server again, and the page shows on its return what was
 * read. Every change bumps a version, so that an answer of the server known to predate one leaves the marks alone.
 */
class KeptMarksMemory internal constructor(private val clock: () -> Long) {
    private val marks = RecentEntries<Long, KeptMarks>(REMEMBERED_NOVELS)
    private var version = 0L

    /** The marks kept for the novel, however old, with what this device wrote since; null when none are kept. */
    fun of(novelId: Long): ChapterActivity? = marks[novelId]?.activity()

    /** A novel the server has just created: the member has read none of it yet. */
    fun startEmpty(novelId: Long) = synchronized(marks) {
        if (marks[novelId] == null) marks.put(novelId, KeptMarks(emptyMap(), emptySet(), clock(), ++version))
    }

    /** The reading of one chapter as this device just recorded it. */
    fun record(novelId: Long, progress: ChapterProgress) = change(novelId) {
        it.copy(progress = it.progress + (progress.chapterId to progress))
    }

    /** A chapter this device just bookmarked, or unbookmarked. */
    fun bookmark(novelId: Long, chapterId: Long, bookmarked: Boolean) = change(novelId) {
        it.copy(bookmarks = if (bookmarked) it.bookmarks + chapterId else it.bookmarks - chapterId)
    }

    /** The marks as the page of the novel shows them after the member changed some. */
    fun replace(novelId: Long, progress: Map<Long, ChapterProgress>, bookmarks: Set<Long>) = change(novelId) {
        it.copy(progress = progress, bookmarks = bookmarks)
    }

    internal fun fresh(novelId: Long): ChapterActivity? =
        marks[novelId]?.takeIf { clock() - it.fetchedAt < MARKS_FRESH_MILLIS }?.activity()

    internal fun sent() = synchronized(marks) { Sent(clock(), version) }

    /** Marks this device changed after the request left stay as they are: the answer may predate them. */
    internal fun settle(novelId: Long, activity: ChapterActivity, sent: Sent) = synchronized(marks) {
        val progress = activity.progress ?: return@synchronized
        val bookmarks = activity.bookmarks ?: return@synchronized
        val local = marks[novelId]

        if (local == null || local.version <= sent.version) {
            marks.put(novelId, KeptMarks(progress, bookmarks, sent.at, ++version))
        }
    }

    internal fun clear() = synchronized(marks) { marks.clear() }

    private fun change(novelId: Long, update: (KeptMarks) -> KeptMarks) = synchronized(marks) {
        marks[novelId]?.let { kept -> marks.put(novelId, update(kept).copy(version = ++version)) }
    }
}

/**
 * The reading of the member on the chapters of a novel. What the page of a novel last showed of it stays in memory for
 * the session, so that the page opened again draws its marks and its order at once, before the server answers.
 *
 * The marks themselves live in [kept]. The server is asked again once they are [MARKS_FRESH_MILLIS] old; two screens
 * asking at once share a request.
 */
class ChapterActivityRepository(
    val progressRepository: ProgressRepository,
    val favoriteRepository: FavoriteRepository,
    clock: () -> Long = System::currentTimeMillis,
) : SessionScoped {
    val kept = KeptMarksMemory(clock)

    private val shown = RecentEntries<Long, NovelReadingShown>(REMEMBERED_NOVELS)
    private val loads = mutableMapOf<Long, CompletableDeferred<ChapterActivity>>()

    private var session = 0

    /** The marks of the novel as the server has them now; a request under way for them is awaited. */
    suspend fun forNovel(novelId: Long): ChapterActivity {
        val mine = CompletableDeferred<ChapterActivity>()
        val running = synchronized(loads) { loads.putIfAbsent(novelId, mine) }

        if (running != null) return awaitLoad(novelId, running)

        return try {
            fetch(novelId).also(mine::complete)
        } finally {
            synchronized(loads) { loads.remove(novelId, mine) }
            mine.cancel()
        }
    }

    /** The marks kept for the novel while they are fresh, else as the server has them now. */
    suspend fun recent(novelId: Long): ChapterActivity = kept.fresh(novelId) ?: forNovel(novelId)

    fun lastShown(novelId: Long): NovelReadingShown? = shown[novelId]

    /** The session a page opens in, which [remember] then names. */
    @Synchronized
    fun session(): Int = session

    /**
     * Kept only while the [session] the page opened in lasts: a page of the previous member can be cleared after the
     * next one signed in, since the navigation of a session outlives its end.
     */
    @Synchronized
    fun remember(novelId: Long, session: Int, reading: NovelReadingShown) {
        if (session == this.session) shown.put(novelId, reading)
    }

    /** Another member may sign in next. */
    @Synchronized
    fun forget() {
        session += 1
        shown.clear()
        kept.clear()
    }

    override fun onSessionEnded() = forget()

    private suspend fun fetch(novelId: Long): ChapterActivity = coroutineScope {
        val sent = kept.sent()
        val opened = session()
        val progress = async { progressRepository.getNovelProgress(novelId) }
        val favorites = async { favoriteRepository.getForNovel(novelId) }
        val activity = ChapterActivity(
            progress = progress.await().dataOrNull()?.associateBy { it.chapterId },
            bookmarks = favorites.await().dataOrNull()?.map { it.chapterId }?.toSet(),
        )

        if (opened == session()) kept.settle(novelId, activity, sent)
        activity
    }

    // The fetch of another caller that was cancelled is done again for this one.
    private suspend fun awaitLoad(novelId: Long, running: CompletableDeferred<ChapterActivity>) = try {
        running.await()
    } catch (_: CancellationException) {
        currentCoroutineContext().ensureActive()
        forNovel(novelId)
    }
}

/** When a request of the marks left, and the [version] of the marks kept then. */
internal class Sent(val at: Long, val version: Long)

private fun KeptMarks.activity() = ChapterActivity(progress, bookmarks)
