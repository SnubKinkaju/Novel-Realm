package com.novelrealm.mobile.core.data.passage

import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val CHAPTER_ID = 7L
private const val BLOCK_INDEX = 4

/** The activity the reader fetches with the text of a chapter, or ahead of it, reaches the panel without a new call. */
class PassageActivityMemoryTest {

    private val api = FakePassageActivityApi()
    private val calls = mutableListOf<Long>()
    private val memory = PassageRepository(api, FakePassageCommentApi()).activities

    init {
        api.onActivity = { chapterId ->
            calls += chapterId
            chapterActivity(listOf(blockActivity(BLOCK_INDEX, commentCount = calls.size.toLong())))
        }
    }

    @Test
    fun theOpeningOfTheTextTakesTheRequestTheReaderStarted() = runTest {
        memory.request(CHAPTER_ID, backgroundScope)

        val activity = memory.opening(CHAPTER_ID).dataOrNull()

        assertEquals(listOf(CHAPTER_ID), calls)
        assertEquals(1L, activity?.blocks?.single()?.commentCount)
    }

    @Test
    fun aRequestIsTakenOnceAndALaterOpeningAsksAgain() = runTest {
        memory.request(CHAPTER_ID, backgroundScope).await()
        memory.opening(CHAPTER_ID)

        val again = memory.opening(CHAPTER_ID).dataOrNull()

        assertEquals(2, calls.size)
        assertEquals(2L, again?.blocks?.single()?.commentCount)
    }

    @Test
    fun theActivityFetchedAheadStaysInMemoryAndIsNotFetchedTwice() = runTest {
        assertNull(memory.cached(CHAPTER_ID))

        memory.prefetch(CHAPTER_ID)
        memory.prefetch(CHAPTER_ID)

        assertEquals(1, calls.size)
        assertEquals(1L, memory.cached(CHAPTER_ID)?.blocks?.single()?.commentCount)
    }

    @Test
    fun aChapterFetchedAheadOpensOnItsActivityWithoutAskingAgain() = runTest {
        memory.prefetch(CHAPTER_ID)
        memory.request(CHAPTER_ID, backgroundScope)

        val activity = memory.opening(CHAPTER_ID).dataOrNull()

        assertEquals(listOf(CHAPTER_ID), calls)
        assertEquals(1L, activity?.blocks?.single()?.commentCount)
    }

    @Test
    fun theNextMemberNeverStartsFromTheActivityThePreviousOneFetched() = runTest {
        memory.prefetch(CHAPTER_ID)
        memory.request(CHAPTER_ID + 1, backgroundScope).await()

        memory.onSessionEnded()

        assertNull(memory.cached(CHAPTER_ID))
        memory.opening(CHAPTER_ID + 1)
        assertEquals(3, calls.size)
    }

    @Test
    fun anAnswerThePreviousMemberWaitedForIsNotKept() = runTest {
        api.onActivity = { chapterId ->
            memory.onSessionEnded()
            chapterActivity(listOf(blockActivity(BLOCK_INDEX, commentCount = chapterId)))
        }

        memory.fetch(CHAPTER_ID)

        assertNull(memory.cached(CHAPTER_ID))
    }
}
