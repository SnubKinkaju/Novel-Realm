package com.novelrealm.mobile.core.data.passage

import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val CHAPTER_ID = 7L
private const val BLOCK_INDEX = 4

/** The activity the reader fetches with the text of a chapter, or ahead of it, reaches the panel without a new call. */
class PassageRepositoryActivityMemoryTest {

    private val api = FakePassageActivityApi()
    private val calls = mutableListOf<Long>()
    private val repository = PassageRepository(api, FakePassageCommentApi())

    init {
        api.onActivity = { chapterId ->
            calls += chapterId
            chapterActivity(listOf(blockActivity(BLOCK_INDEX, commentCount = calls.size.toLong())))
        }
    }

    @Test
    fun theOpeningOfTheTextTakesTheRequestTheReaderStarted() = runTest {
        repository.requestActivity(CHAPTER_ID, backgroundScope)

        val activity = repository.openingActivity(CHAPTER_ID).dataOrNull()

        assertEquals(listOf(CHAPTER_ID), calls)
        assertEquals(1L, activity?.blocks?.single()?.commentCount)
    }

    @Test
    fun aRequestIsTakenOnceAndALaterOpeningAsksAgain() = runTest {
        repository.requestActivity(CHAPTER_ID, backgroundScope).await()
        repository.openingActivity(CHAPTER_ID)

        val again = repository.openingActivity(CHAPTER_ID).dataOrNull()

        assertEquals(2, calls.size)
        assertEquals(2L, again?.blocks?.single()?.commentCount)
    }

    @Test
    fun theActivityFetchedAheadStaysInMemoryAndIsNotFetchedTwice() = runTest {
        assertNull(repository.cachedActivity(CHAPTER_ID))

        repository.prefetchActivity(CHAPTER_ID)
        repository.prefetchActivity(CHAPTER_ID)

        assertEquals(1, calls.size)
        assertEquals(1L, repository.cachedActivity(CHAPTER_ID)?.blocks?.single()?.commentCount)
    }
}
