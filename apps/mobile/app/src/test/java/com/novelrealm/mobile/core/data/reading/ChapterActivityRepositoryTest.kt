package com.novelrealm.mobile.core.data.reading

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOVEL_ID = 4L
private const val FIRST = 40L
private const val SECOND = 41L

/** Older than the marks the app keeps stand in for the server's. */
private const val MARKS_AGE = 120_000L

class ChapterActivityRepositoryTest {

    private var time = 1_000L
    private var gate: CompletableDeferred<Unit>? = null

    /** The requests of the marks, in order. */
    private val calls = mutableListOf<String>()

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = {
            calls += "progress"
            gate?.await()
            listOf(chapterProgress(chapterId = FIRST, read = true))
        }
    }

    private val favoriteApi = FakeChapterFavoriteApi().apply {
        onListForNovel = { novelId ->
            calls += "favorites"
            listOf(chapterFavorite(chapterId = SECOND, novelId = novelId))
        }
    }

    private val marks = ChapterActivityRepository(ProgressRepository(progressApi), FavoriteRepository(favoriteApi),
        clock = { time })

    @Test
    fun twoScreensAskingForTheMarksAtOnceShareOneRequest() = runTest {
        gate = CompletableDeferred()

        val page = async { marks.forNovel(NOVEL_ID) }
        val reader = async { marks.forNovel(NOVEL_ID) }

        runCurrent()
        gate?.complete(Unit)

        assertEquals(page.await(), reader.await())
        assertEquals(listOf("progress", "favorites"), calls)
    }

    @Test
    fun freshMarksComeFromMemoryAndOldOnesFromTheServer() = runTest {
        marks.forNovel(NOVEL_ID)
        marks.recent(NOVEL_ID)

        assertEquals(2, calls.size)

        time += MARKS_AGE
        marks.recent(NOVEL_ID)

        assertEquals(4, calls.size)
    }

    @Test
    fun whatTheDeviceRecordedAfterTheRequestLeftOutlivesItsAnswer() = runTest {
        marks.forNovel(NOVEL_ID)
        gate = CompletableDeferred()
        time += MARKS_AGE

        val refresh = async { marks.forNovel(NOVEL_ID) }

        runCurrent()
        marks.kept.record(NOVEL_ID, ChapterProgress(SECOND, read = true))
        marks.kept.bookmark(NOVEL_ID, FIRST, bookmarked = true)
        gate?.complete(Unit)
        refresh.await()

        val kept = marks.kept.of(NOVEL_ID)

        assertEquals(true, kept?.progress?.get(SECOND)?.read)
        assertEquals(setOf(FIRST, SECOND), kept?.bookmarks)
    }

    @Test
    fun aNovelTheServerJustCreatedHasNoMarksAndAsksForNone() = runTest {
        marks.kept.startEmpty(NOVEL_ID)

        assertEquals(ChapterActivity(emptyMap(), emptySet()), marks.recent(NOVEL_ID))
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun marksAreForgottenWhenTheSessionEnds() = runTest {
        marks.forNovel(NOVEL_ID)
        marks.onSessionEnded()

        assertNull(marks.kept.of(NOVEL_ID))
    }
}
