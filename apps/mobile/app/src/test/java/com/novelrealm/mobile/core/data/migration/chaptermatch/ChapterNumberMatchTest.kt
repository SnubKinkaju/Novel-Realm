package com.novelrealm.mobile.core.data.migration.chaptermatch

import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.networkChapter
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

private val TARGET_FETCH = SEED_TIME + 3.days

class ChapterNumberMatchTest {

    private fun chapter(id: Long, number: Double, fetchedAt: Instant = TARGET_FETCH) =
        networkChapter(novelId = 1, index = id.toInt(), fetchedAt = fetchedAt).copy(id = id, chapterNumber = number)

    @Test
    fun everyChapterUpToTheHighestReadNumberIsRead() {
        val previous = listOf(chapter(1, 1.0).copy(read = true), chapter(2, 2.0), chapter(3, 3.0).copy(read = true))
        val target = listOf(chapter(11, 1.0), chapter(12, 2.5), chapter(13, 3.0), chapter(14, 4.0))

        val read = ChapterNumberMatch.match(previous, target).filter { it.read == true }.map { it.chapterId }

        assertEquals(listOf(11L, 12L, 13L), read)
    }

    @Test
    fun aChapterOfTheSameNumberTakesTheBookmarkAndTheFetchDate() {
        val previous = listOf(chapter(1, 1.0, fetchedAt = SEED_TIME).copy(bookmark = true), chapter(2, 2.0))
        val target = listOf(chapter(11, 1.0), chapter(12, 2.0), chapter(13, 7.0))

        val matches = ChapterNumberMatch.match(previous, target)

        assertEquals(listOf(
            ChapterMatch(11, read = null, bookmark = true, dateFetch = SEED_TIME),
            ChapterMatch(12, read = null, bookmark = false, dateFetch = TARGET_FETCH),
        ), matches)
    }

    @Test
    fun aChapterWithoutARecognizedNumberTakesNothing() {
        val previous = listOf(chapter(1, 5.0).copy(read = true))
        val target = listOf(chapter(11, -1.0))

        assertEquals(emptyList<ChapterMatch>(), ChapterNumberMatch.match(previous, target))
    }
}
