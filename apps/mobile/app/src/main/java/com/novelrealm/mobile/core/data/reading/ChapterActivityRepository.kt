package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.model.ChapterListViewResponse
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.mobile.core.data.catalog.RecentEntries
import com.novelrealm.mobile.core.data.session.SessionScoped
import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** As many as the chapter lists the chapter repository keeps, so that a page opened again finds both. */
private const val REMEMBERED_NOVELS = 4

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

/**
 * The reading of the member on the chapters of a novel. What the page of a novel last showed of it stays in memory for
 * the session, so that the page opened again draws its marks and its order at once, before the server answers.
 */
class ChapterActivityRepository(
    private val progressRepository: ProgressRepository,
    private val favoriteRepository: FavoriteRepository,
) : SessionScoped {
    private val shown = RecentEntries<Long, NovelReadingShown>(REMEMBERED_NOVELS)

    private var session = 0

    suspend fun forNovel(novelId: Long): ChapterActivity = coroutineScope {
        val progress = async { progressRepository.getNovelProgress(novelId) }
        val favorites = async { favoriteRepository.getForNovel(novelId) }

        ChapterActivity(
            progress = progress.await().dataOrNull()?.associateBy { it.chapterId },
            bookmarks = favorites.await().dataOrNull()?.map { it.chapterId }?.toSet(),
        )
    }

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
    }

    override fun onSessionEnded() = forget()
}
