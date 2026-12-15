package com.novelrealm.mobile.feature.reader.chapter

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.anchor.ChapterAnchors
import com.novelrealm.mobile.core.data.anchor.FakeAnnotationAnchorApi
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.anchor.annotationAnchor
import com.novelrealm.mobile.core.data.anchor.refusal
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.chapteractivity.PassageLanding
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
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.reader.passage.social.MovedPassage
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 5L
private const val COMMENT_ID = 9L
private const val FORBIDDEN = 403
private const val ANCHOR_WAIT_MILLIS = 1_000L
private val WRITTEN = listOf("Alpha.", "Bravo.", "Charlie.", "Delta.").joinToString("\n")

private val Chapter = chapterResponse(id = 21L, novelId = NOVEL_ID, chapterNumber = 1)

/** The passage a notification, a comment or a shared quote opens the reader on, placed by its anchor. */
class ReaderViewModelPassageTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val written = ChapterAnchors(WRITTEN)
    private var text = WRITTEN

    private val chapterApi = FakeChapterApi().apply {
        onFindAllByNovel = { listOf(Chapter) }
        onFindById = { chapterDetailResponse(Chapter, content = text) }
    }

    private val anchorApi = FakeAnnotationAnchorApi()

    @Test
    fun aCommentOpensOnTheParagraphItsAnchorLandsOnInTheTextShown() = runTest {
        text = "Foreword.\n$WRITTEN"
        anchorApi.onAnchor = { annotationAnchor(it, Chapter.id, stored(blockIndex = 1)) }

        val state = reader(route(block = 1, commentId = COMMENT_ID)).uiState.value

        assertEquals(listOf(COMMENT_ID), anchorApi.requested)
        assertEquals(PassageLanding.Found(2, stored(blockIndex = 1)), state.passage)
        assertEquals(2, state.passageFocus().requestedBlock)
        assertEquals(COMMENT_ID, state.passageFocus().requestedComment)
        assertEquals(stored(blockIndex = 1), state.passageFocus().landed)
    }

    @Test
    fun aCommentWhoseParagraphLeftTheTextOpensItsThreadApartWithItsExcerpt() = runTest {
        text = "Alpha.\nCharlie.\nDelta."
        anchorApi.onAnchor = { annotationAnchor(it, Chapter.id, stored(blockIndex = 1)) }

        val state = reader(route(block = 1, commentId = COMMENT_ID)).uiState.value
        val focus = state.passageFocus()

        assertEquals(NO_BLOCK, focus.requestedBlock)
        assertEquals(MovedPassage(listOf(stored(blockIndex = 1)), "Bravo."), focus.moved)
        assertEquals(emptyList<ReaderNotice>(), state.notices)
    }

    @Test
    fun withoutTheAnchorOfItsCommentTheReaderOpensAtTheIndexOfItsRoute() = runTest {
        anchorApi.onAnchor = { throw refusal(FORBIDDEN, "ANNOTATION_SPOILER_HIDDEN") }

        val state = reader(route(block = 1, commentId = COMMENT_ID)).uiState.value

        assertEquals(null, state.passage)
        assertEquals(1, state.passageFocus().requestedBlock)
    }

    @Test
    fun aTextThatIsReadyWaitsForTheAnchorOfItsCommentOnlyAMoment() = runTest {
        anchorApi.onAnchor = { awaitCancellation() }

        val viewModel = reader(route(block = 1, commentId = COMMENT_ID))
        val waiting = viewModel.uiState.value.chapter
        advanceTimeBy(ANCHOR_WAIT_MILLIS + 1)

        val state = viewModel.uiState.value

        assertEquals(null, waiting)
        assertEquals(Chapter.id, state.chapter?.id)
        assertEquals(null, state.passage)
        assertEquals(1, state.passageFocus().requestedBlock)
    }

    @Test
    fun aSharedQuoteWhosePassageLeftTheTextOpensTheChapterAndSaysSo() = runTest {
        text = "Alpha.\nDelta."

        val quote = stored(blockIndex = 1).copy(blockCount = 2, rangeHash = written.rangeHashOf(1, 2), excerpt = null)

        val state = reader(route(block = 1, anchor = quote.encode())).uiState.value

        assertEquals(emptyList<Long>(), anchorApi.requested)
        assertEquals(PassageLanding.Moved(quote), state.passage)
        assertEquals(listOf(UiText.Resource(R.string.reader_quote_moved_notice)), state.notices.map { it.message })
    }

    @Test
    fun aSharedQuoteOverSeveralParagraphsOpensWhereItsRangeIsFoundWhole() = runTest {
        text = "Foreword.\nBravo.\n$WRITTEN"

        val quote = stored(blockIndex = 1).copy(blockCount = 2, rangeHash = written.rangeHashOf(1, 2))

        val state = reader(route(block = 1, anchor = quote.encode())).uiState.value

        assertEquals(PassageLanding.Found(3, quote), state.passage)
        assertEquals(3, state.passageFocus().requestedBlock)
    }

    private fun stored(blockIndex: Int): StoredAnchor {
        val anchor = written.anchorAt(blockIndex)

        return StoredAnchor(blockIndex, anchor.textHash, anchor.previousHash, anchor.nextHash,
            excerpt = written.excerptAt(blockIndex))
    }

    private fun route(block: Int, commentId: Long = NO_COMMENT, anchor: String? = null): SavedStateHandle =
        SavedStateHandle(mapOf("novelId" to NOVEL_ID, "chapterId" to Chapter.id, "block" to block,
            "commentId" to commentId) + listOfNotNull(anchor?.let { "anchor" to it }))

    private fun reader(handle: SavedStateHandle) = ReaderViewModel(
        savedStateHandle = handle,
        chapterRepository = ChapterRepository(chapterApi),
        marks = NovelMarks(ProgressRepository(FakeChapterProgressApi()), FavoriteRepository(FakeChapterFavoriteApi())),
        preferencesStore = PreferencesStore(
            storage = InMemorySharedPreferences(),
            scope = CoroutineScope(mainDispatcherRule.dispatcher),
            pushToServer = { ApiResult.Success(Unit) },
        ),
        chapterActivity = ChapterActivityRepository(
            notificationRepository(),
            PassageRepository(FakePassageActivityApi(), FakePassageCommentApi()),
            AnchorRepository(anchorApi, mainDispatcherRule.dispatcher),
        ),
    )
}
