package com.novelrealm.mobile.core.data.live

import com.novelrealm.client.model.SourceKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val CHAPTER_ID = 7L

@OptIn(ExperimentalCoroutinesApi::class)
class ChapterLiveRepositoryTest {

    private val liveApi = FakeChapterLiveApi()

    @Test
    fun theDiscussionEventsOfTheStreamBecomeChangesAndTheOthersAreSkipped() = runTest {
        liveApi.onConnect = {
            flow {
                emit(LiveSignal.Opened)
                emit(discussionEvent(SourceKind.PASSAGE_COMMENT, blockIndex = 3))
                emit(LiveSignal.Received(ServerSentEvent(name = "notification", data = """{"seq":1}""")))
                emit(LiveSignal.Received(ServerSentEvent(name = "discussion", data = """{"kind":"POLL"}""")))
                emit(LiveSignal.Received(ServerSentEvent(name = "discussion", data = "not json")))
                emit(discussionEvent(SourceKind.CHAPTER_COMMENT))
                awaitCancellation()
            }
        }

        val changes = chapterLiveRepository(liveApi, backgroundScope).follow(CHAPTER_ID).take(2).toList()

        assertEquals(
            listOf(
                DiscussionChange(SourceKind.PASSAGE_COMMENT, blockIndex = 3),
                DiscussionChange(SourceKind.CHAPTER_COMMENT, blockIndex = null),
            ),
            changes,
        )
    }

    @Test
    fun aConnectionThatFailsIsOpenedAgainAfterAWaitThatDoubles() = runTest {
        liveApi.onConnect = { flow { throw IOException("offline") } }

        followInBackground()

        assertEquals(1, liveApi.connections)
        assertConnectionsAfter(1.seconds, expected = 2)
        assertConnectionsAfter(2.seconds, expected = 3)
        assertConnectionsAfter(4.seconds, expected = 4)
    }

    @Test
    fun aConnectionThatHeldBringsTheWaitBackToOneSecond() = runTest {
        var attempt = 0
        liveApi.onConnect = {
            attempt++

            if (attempt < 3) flow { throw IOException("offline") } else heldConnection(10.seconds)
        }

        followInBackground()
        advanceTimeBy(3.seconds + 1.milliseconds)
        assertEquals(3, liveApi.connections)
        advanceTimeBy(10.seconds)

        assertConnectionsAfter(1.seconds, expected = 4)
    }

    @Test
    fun aStreamThatEndsRightAfterOpeningIsOpenedAgainAfterAWaitThatDoubles() = runTest {
        liveApi.onConnect = { heldConnection(2.seconds) }

        followInBackground()

        assertEquals(1, liveApi.connections)
        assertConnectionsAfter(2.seconds + 1.seconds, expected = 2)
        assertConnectionsAfter(2.seconds + 2.seconds, expected = 3)
        assertConnectionsAfter(2.seconds + 4.seconds, expected = 4)
    }

    @Test
    fun aStreamOpenedAgainReportsThatAnythingMayHaveChanged() = runTest {
        liveApi.onConnect = { flowOf(LiveSignal.Opened) }

        val repository = chapterLiveRepository(liveApi, backgroundScope)
        val changes = mutableListOf<DiscussionChange>()

        backgroundScope.launch { repository.follow(CHAPTER_ID).collect { changes += it } }
        runCurrent()
        assertEquals(emptyList<DiscussionChange>(), changes)

        advanceTimeBy(1.seconds + 1.milliseconds)

        assertEquals(
            listOf(
                DiscussionChange(SourceKind.CHAPTER_COMMENT, blockIndex = null),
                DiscussionChange(SourceKind.PASSAGE_COMMENT, blockIndex = null),
            ),
            changes,
        )
    }

    @Test
    fun aStreamTheServerRefusesIsNotOpenedAgain() = runTest {
        liveApi.onConnect = { flow { throw LiveStreamRefusedException(status = 404) } }

        val changes = chapterLiveRepository(liveApi, backgroundScope).follow(CHAPTER_ID).toList()
        advanceTimeBy(1.minutes)

        assertEquals(emptyList<DiscussionChange>(), changes)
        assertEquals(1, liveApi.connections)
    }

    @Test
    fun thePanelsOfOneChapterShareAConnectionThatClosesWhenNoneCollects() = runTest {
        val repository = chapterLiveRepository(liveApi, backgroundScope)
        val text = backgroundScope.launch { repository.changes(CHAPTER_ID).collect {} }
        val comments = backgroundScope.launch { repository.changes(CHAPTER_ID).collect {} }
        runCurrent()

        assertEquals(1, liveApi.openConnections)

        text.cancel()
        comments.cancel()
        runCurrent()

        assertEquals(0, liveApi.openConnections)
        assertEquals(1, liveApi.connections)
    }

    @Test
    fun aChapterNoLongerCollectedLeavesNothingRunningInTheApplicationScope() = runTest {
        val application = SupervisorJob()
        val repository = chapterLiveRepository(liveApi, backgroundScope + application)

        repeat(21) { read ->
            val panel = backgroundScope.launch { repository.changes(CHAPTER_ID + read).collect {} }
            runCurrent()
            panel.cancel()
            runCurrent()
        }

        assertEquals(0, application.children.count())
        assertEquals(0, liveApi.openConnections)
        assertEquals(21, liveApi.connections)
    }

    @Test
    fun aPanelStillOnThePreviousChapterKeepsReceivingItsChanges() = runTest {
        val previousServer = MutableSharedFlow<LiveSignal>()
        liveApi.onConnect = { chapterId ->
            if (chapterId == CHAPTER_ID) openedConnection(previousServer) else flow { awaitCancellation() }
        }

        val repository = chapterLiveRepository(liveApi, backgroundScope)
        val changes = mutableListOf<DiscussionChange>()
        backgroundScope.launch { repository.changes(CHAPTER_ID).collect { changes += it } }
        backgroundScope.launch { repository.changes(CHAPTER_ID + 1).collect {} }
        runCurrent()

        previousServer.emit(discussionEvent(SourceKind.CHAPTER_COMMENT))
        runCurrent()

        assertEquals(listOf(DiscussionChange(SourceKind.CHAPTER_COMMENT, blockIndex = null)), changes)
    }

    private fun TestScope.followInBackground() {
        val repository = chapterLiveRepository(liveApi, backgroundScope, testTimeSource)

        backgroundScope.launch { repository.follow(CHAPTER_ID).collect {} }
        runCurrent()
    }

    private fun heldConnection(duration: Duration) = flow {
        emit(LiveSignal.Opened)
        delay(duration)
    }

    private fun TestScope.assertConnectionsAfter(wait: Duration, expected: Int) {
        advanceTimeBy(wait - 1.milliseconds)
        assertEquals(expected - 1, liveApi.connections)

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals(expected, liveApi.connections)
    }
}
