package com.novelrealm.mobile.feature.novel.download

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.ui.download.DownloadAmount
import com.novelrealm.mobile.feature.novel.chapters.NovelChapterList
import org.junit.Assert.assertEquals
import org.junit.Test

private const val CHAPTERS = 30
private const val MOST_CHAPTERS = 25

class NovelDownloadActionsTest {

    @Test
    fun theNext25TakeTheFirst25UnreadChaptersInReadingOrder() {
        val chapters = (1..CHAPTERS).map { chapter(it.toLong()) }
        val list = shownList(chapters, read = setOf(1L))

        val targets = list.downloadTargets(DownloadAmount.NEXT_25, custom = 0, descending = false)

        assertEquals((2L..MOST_CHAPTERS + 1L).toList(), targets.map { it.id })
    }

    @Test
    fun theBookmarkedChoiceTakesEveryBookmarkedChapterNotOnTheDeviceReadOrNot() {
        val chapters = (1L..5L).map { chapter(it, bookmark = it != 2L) }
        val list = shownList(chapters, read = setOf(3L), states = mapOf(4L to Download.State.DOWNLOADED))

        val targets = list.downloadTargets(DownloadAmount.BOOKMARKED, custom = 0, descending = false)

        assertEquals(listOf(1L, 3L, 5L), targets.map { it.id })
    }

    @Test
    fun theMenuOffersMihonsChoicesBesideItsOwn() {
        assertEquals(listOf(DownloadAmount.NEXT_1, DownloadAmount.NEXT_5, DownloadAmount.NEXT_10,
            DownloadAmount.NEXT_25, DownloadAmount.CUSTOM, DownloadAmount.UNREAD, DownloadAmount.BOOKMARKED,
            DownloadAmount.ALL), DownloadAmount.entries)
    }

    private fun chapter(id: Long, bookmark: Boolean = false): Chapter =
        networkChapter(novelId = 1, index = id.toInt()).copy(id = id, bookmark = bookmark)

    private fun shownList(chapters: List<Chapter>, read: Set<Long> = emptySet(),
        states: Map<Long, Download.State> = emptyMap()): NovelChapterList {
        val shown = chapters.map { it.copy(read = it.id in read) }

        return NovelChapterList(shown, emptyList(), shown.size, 0, false, downloadStates = states)
    }
}
