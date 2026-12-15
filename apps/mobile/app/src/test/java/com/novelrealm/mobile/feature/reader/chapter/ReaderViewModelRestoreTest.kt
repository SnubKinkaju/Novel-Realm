package com.novelrealm.mobile.feature.reader.chapter

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.anchor.FakeAnnotationAnchorApi
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.notification.FakeNotificationApi
import com.novelrealm.mobile.core.data.notification.notificationRepository
import com.novelrealm.mobile.core.data.passage.FakePassageActivityApi
import com.novelrealm.mobile.core.data.passage.FakePassageCommentApi
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository as NovelMarks
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.core.data.textposition.TextPositionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 7L
private const val COMMENT_ID = 900L
private const val BLOCK = 4
private const val SAVED_PERCENT = 40

/** What a comment notification asks of the reader. */
private val TargetArguments = mapOf("block" to BLOCK, "openComments" to true, "commentId" to COMMENT_ID)

private val Fifth = chapterResponse(id = 105L, novelId = NOVEL_ID, chapterNumber = 5)
private val Sixth = chapterResponse(id = 106L, novelId = NOVEL_ID, chapterNumber = 6)
private val Seventh = chapterResponse(id = 107L, novelId = NOVEL_ID, chapterNumber = 7)

/** What the reader keeps of its own in the saved state, beside the route the navigation restores. */
class ReaderViewModelRestoreTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val chapters = listOf(Fifth, Sixth, Seventh)
    private var offline = false

    private val chapterApi = FakeChapterApi().apply {
        onFindAllByNovel = { chapters }

        onFindById = { id ->
            if (offline) throw IOException("offline")
            chapterDetailResponse(chapters.first { it.id == id }, content = "Chapitre $id")
        }
    }

    private var progress = emptyList<ChapterProgressResponse>()
    private val openings = mutableListOf<Long>()

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = { progress }
        onOpen = { openings += it }
        onSavePosition = { chapterId, body -> chapterProgress(chapterId = chapterId, scrollPosition = body.percent) }
    }

    @Test
    fun aReaderRestoredAfterTheDeathOfItsProcessShowsTheChapterBeingRead() = runTest {
        val handle = routeHandle()
        val reader = reader(handle)
        reader.read(Fifth.id)
        reader.onAction(ReaderAction.OpenNext)
        reader.read(Sixth.id)
        reader.onAction(ReaderAction.OpenNext)
        reader.read(Seventh.id)

        val restored = reader(handle.restored())
        restored.read(restored.uiState.value.chapter?.id ?: Fifth.id)

        assertEquals(Seventh.id, restored.uiState.value.chapter?.id)
        assertEquals(listOf(Fifth.id, Sixth.id, Seventh.id, Seventh.id), openings)
    }

    @Test
    fun aReaderRestoredBeforeLeavingItsChapterStillReachesWhatItWasOpenedFor() = runTest {
        val handle = routeHandle(TargetArguments)
        reader(handle).read(Fifth.id)

        val restored = reader(handle.restored())
        restored.read(Fifth.id)

        val route = restored.uiState.value.route

        assertEquals(Fifth.id, restored.uiState.value.chapter?.id)
        assertEquals(BLOCK, route.block)
        assertEquals(COMMENT_ID, route.commentId)
        assertTrue(openings.isEmpty())
    }

    @Test
    fun aReturnToTheChapterOfACommentIsAnOpeningWithNothingToReach() = runTest {
        val reader = reader(routeHandle(TargetArguments))
        reader.read(Fifth.id)
        reader.onAction(ReaderAction.OpenNext)
        reader.read(Sixth.id)
        reader.onAction(ReaderAction.OpenPrevious)
        reader.read(Fifth.id)

        val route = reader.uiState.value.route

        assertEquals(listOf(Sixth.id, Fifth.id), openings)
        assertEquals(NO_BLOCK, route.block)
        assertEquals(NO_COMMENT, route.commentId)
        assertFalse(route.openComments)
    }

    @Test
    fun aRestorationAfterAReturnToTheRouteChapterDoesNotReachItsTargetAgain() = runTest {
        val handle = routeHandle(TargetArguments)
        val reader = reader(handle)
        reader.read(Fifth.id)
        reader.onAction(ReaderAction.OpenNext)
        reader.read(Sixth.id)
        reader.onAction(ReaderAction.OpenPrevious)
        reader.read(Fifth.id)

        val restored = reader(handle.restored()).uiState.value

        assertEquals(Fifth.id, restored.chapter?.id)
        assertEquals(NO_COMMENT, restored.route.commentId)
        assertEquals(NO_BLOCK, restored.route.block)
    }

    @Test
    fun aReturnToAChapterOpenedFromItsTopResumesAtItsSavedPosition() = runTest {
        progress = listOf(chapterProgress(chapterId = Fifth.id, scrollPosition = SAVED_PERCENT))

        val reader = reader(routeHandle(mapOf("fromTop" to true)))
        val first = reader.uiState.value.initialPercent
        reader.onAction(ReaderAction.OpenNext)
        reader.onAction(ReaderAction.OpenPrevious)

        assertEquals(0, first)
        assertEquals(SAVED_PERCENT, reader.uiState.value.initialPercent)
    }

    @Test
    fun aPositionSavedBeforeTheListCountsThePageUntilTheReaderSavesOneInText() = runTest {
        progress = listOf(chapterProgress(chapterId = Fifth.id, scrollPosition = SAVED_PERCENT))

        val positions = TextPositionStore()

        val first = reader(routeHandle(), positions)
        val before = first.uiState.value.initialPercentCountsText

        first.onAction(ReaderAction.ScrollPercent(SAVED_PERCENT + 1, Fifth.id))
        progress = listOf(chapterProgress(chapterId = Fifth.id, scrollPosition = SAVED_PERCENT + 1))

        val again = reader(routeHandle(), positions).uiState.value

        assertFalse(before)
        assertTrue(again.initialPercentCountsText)
    }

    @Test
    fun aPositionTheWebSavesAfterTheReaderCountsThePageAgain() = runTest {
        progress = listOf(chapterProgress(chapterId = Fifth.id, scrollPosition = SAVED_PERCENT))

        val positions = TextPositionStore()

        reader(routeHandle(), positions).onAction(ReaderAction.ScrollPercent(SAVED_PERCENT + 1, Fifth.id))
        progress = listOf(chapterProgress(chapterId = Fifth.id, scrollPosition = SAVED_PERCENT + 2))

        assertFalse(reader(routeHandle(), positions).uiState.value.initialPercentCountsText)
    }

    @Test
    fun aRetryAfterAFailedFirstOpeningKeepsWhatTheReaderWasOpenedFor() = runTest {
        progress = listOf(chapterProgress(chapterId = Fifth.id, scrollPosition = SAVED_PERCENT))
        offline = true

        val reader = reader(routeHandle(mapOf("fromTop" to true)))
        offline = false
        reader.onAction(ReaderAction.Retry)

        assertEquals(Fifth.id, reader.uiState.value.chapter?.id)
        assertEquals(0, reader.uiState.value.initialPercent)
    }

    private fun ReaderViewModel.read(chapterId: Long) = onAction(ReaderAction.ChapterShown(chapterId))

    private fun routeHandle(target: Map<String, Any> = emptyMap()) =
        SavedStateHandle(mapOf("novelId" to NOVEL_ID, "chapterId" to Fifth.id) + target)

    /** What the system gives back after the death of the process: every key the handle held. */
    private fun SavedStateHandle.restored() = SavedStateHandle(keys().associateWith { get<Any>(it) })

    private fun reader(handle: SavedStateHandle, positions: TextPositionStore = TextPositionStore()) = ReaderViewModel(
        savedStateHandle = handle,
        chapterRepository = ChapterRepository(chapterApi),
        marks = NovelMarks(
            ProgressRepository(progressApi, textPositions = positions),
            FavoriteRepository(FakeChapterFavoriteApi()),
        ),
        preferencesStore = PreferencesStore(
            storage = InMemorySharedPreferences(),
            scope = CoroutineScope(mainDispatcherRule.dispatcher),
            pushToServer = { ApiResult.Success(Unit) },
        ),
        chapterActivity = ChapterActivityRepository(
            notificationRepository(FakeNotificationApi()),
            PassageRepository(FakePassageActivityApi(), FakePassageCommentApi()),
            AnchorRepository(FakeAnnotationAnchorApi(), mainDispatcherRule.dispatcher),
        ),
    )
}
