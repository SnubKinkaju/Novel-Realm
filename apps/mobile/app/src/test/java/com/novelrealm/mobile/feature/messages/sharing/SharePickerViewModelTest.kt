package com.novelrealm.mobile.feature.messages.sharing

import com.novelrealm.client.api.QuoteCardApi
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.FakeGenreApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.offline.OfflineShelf
import com.novelrealm.mobile.core.data.passage.FakeQuoteApi
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.reading.FakeHistoryApi
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 19L

private val Book = MessageShareResponse(null, null, null, null, NOVEL_ID, "Shadow Slave", null, null, false, false)

@OptIn(ExperimentalCoroutinesApi::class)
class SharePickerViewModelTest {
    @get:Rule val main = MainDispatcherRule(StandardTestDispatcher())

    private val listsAsked = mutableListOf<Long>()
    /** The answers of the next list requests, in order; twelve chapters once they run out. */
    private val answers = ArrayDeque<suspend () -> List<ChapterResponse>>()
    private val api = FakeChapterApi().apply {
        onFindAllByNovel = { novelId ->
            listsAsked += novelId
            answers.removeFirstOrNull()?.invoke() ?: chaptersUpTo(12)
        }
    }

    private val chapters = ChapterRepository(api, object : OfflineShelf {
        override suspend fun chapter(chapterId: Long): ChapterDetailResponse? = null

        override suspend fun chapters(novelId: Long): List<ChapterResponse> = chaptersUpTo(2)

        override suspend fun novel(novelId: Long): NovelDetailResponse? = null
    })

    private fun chaptersUpTo(count: Int) = (1..count).map { chapterResponse(id = 100L + it, novelId = NOVEL_ID,
        chapterNumber = it) }

    private fun viewModel(): SharePickerViewModel {
        val cards = Proxy.newProxyInstance(QuoteCardApi::class.java.classLoader, arrayOf(QuoteCardApi::class.java)) {
            _, _, _ -> error("The picker of chapters reads no card")
        } as QuoteCardApi

        return SharePickerViewModel(NovelRepository(FakeNovelApi(), FakeGenreApi()), chapters,
            QuoteRepository(FakeQuoteApi(), cards), HistoryRepository(FakeHistoryApi()))
    }

    private fun read(novel: Long, chapter: Int, at: String) = HistoryEntryResponse(chapter * 10L, chapter, "Titre",
        null, novel, "Roman $novel", false, at, 0)

    @Test
    fun aChapterTitleLosesTheNumberItRepeats() {
        assertEquals(UiText.Resource(R.string.messages_share_chapter_with_title, listOf(2, "Slave Caravan")),
            chapterLabel(2, "Chapter 2 - 2: Slave Caravan"))
        assertEquals(UiText.Resource(R.string.messages_share_chapter_with_title, listOf(1, "La marée 1")),
            chapterLabel(1, "Chapitre 1 — La marée 1"))
        assertEquals(UiText.Resource(R.string.messages_share_chapter_number_label, listOf(12)),
            chapterLabel(12, "Chapitre 12"))
        assertEquals(UiText.Resource(R.string.messages_share_chapter_with_title, listOf(2, "2001")),
            chapterLabel(2, "2001"))
        assertEquals(UiText.Resource(R.string.messages_share_chapter_number_label, listOf(3)), chapterLabel(3, null))
    }

    @Test
    fun theSearchOfAChosenBookLooksForAChapter() {
        assertEquals(R.string.messages_share_search_novel, searchLabel(MessageKind.CHAPTER, null))
        assertEquals(R.string.messages_share_search_chapter, searchLabel(MessageKind.CHAPTER, Book))
        assertEquals(R.string.messages_share_search_quote, searchLabel(MessageKind.QUOTE, null))
    }

    @Test
    fun recentReadsKeepEachNovelOnceNewestFirst() {
        val history = listOf(read(1, 3, "2026-12-01T10:00:00Z"), read(2, 5, "2026-12-03T10:00:00Z"),
            read(1, 4, "2026-12-04T10:00:00Z"))
        val chapters = recentReads(history, MessageKind.CHAPTER)

        assertEquals(listOf(UiText.Resource(R.string.messages_share_recent_chapter, listOf("Roman 1", 4)),
            UiText.Resource(R.string.messages_share_recent_chapter, listOf("Roman 2", 5))), chapters.map { it.label })
        assertEquals(listOf(40L, 50L), chapters.map { it.card.chapterId })
        assertEquals(listOf(UiText.Raw("Roman 1"), UiText.Raw("Roman 2")),
            recentReads(history, MessageKind.NOVEL).map { it.label })
    }

    @Test
    fun theQueriesOfABookFilterItsListFetchedOnce() = runTest {
        val model = viewModel()
        model.onAction(SharePickerAction.Kind(MessageKind.CHAPTER))
        model.onAction(SharePickerAction.Book(Book))
        advanceUntilIdle()

        model.onAction(SharePickerAction.Search("1"))
        advanceUntilIdle()
        model.onAction(SharePickerAction.Search("12"))
        advanceUntilIdle()

        assertEquals(listOf(NOVEL_ID), listsAsked)
        assertEquals(listOf(UiText.Resource(R.string.messages_share_chapter_number_label, listOf(12))),
            model.uiState.value.rows.map { it.label })
    }

    @Test
    fun aListTheNovelPageFetchedShowsAtOnceThenTheBookFetchesItOnceMore() = runTest {
        val published = CompletableDeferred<List<ChapterResponse>>()
        chapters.getChapters(NOVEL_ID)
        answers += { published.await() }

        val model = viewModel()
        model.onAction(SharePickerAction.Kind(MessageKind.CHAPTER))
        model.onAction(SharePickerAction.Book(Book))
        advanceUntilIdle()

        val held = model.uiState.value.rows.size
        published.complete(chaptersUpTo(13))
        advanceUntilIdle()
        model.onAction(SharePickerAction.Search("13"))
        advanceUntilIdle()

        assertEquals(12, held)
        assertEquals(listOf(NOVEL_ID, NOVEL_ID), listsAsked)
        assertEquals(listOf(UiText.Resource(R.string.messages_share_chapter_number_label, listOf(13))),
            model.uiState.value.rows.map { it.label })
    }

    @Test
    fun theDownloadsOfAnOfflineFetchDoNotReplaceTheHeldList() = runTest {
        chapters.getChapters(NOVEL_ID)
        answers += { throw IOException("offline") }

        val model = viewModel()
        model.onAction(SharePickerAction.Kind(MessageKind.CHAPTER))
        model.onAction(SharePickerAction.Book(Book))
        advanceUntilIdle()

        assertEquals(12, model.uiState.value.rows.size)
        assertNull(model.uiState.value.error)
    }

    @Test
    fun anUnreachableServerWithNothingHeldListsTheDownloads() = runTest {
        answers += { throw IOException("offline") }

        val model = viewModel()
        model.onAction(SharePickerAction.Kind(MessageKind.CHAPTER))
        model.onAction(SharePickerAction.Book(Book))
        advanceUntilIdle()

        assertEquals(listOf(UiText.Resource(R.string.messages_share_chapter_number_label, listOf(1)),
            UiText.Resource(R.string.messages_share_chapter_number_label, listOf(2))),
            model.uiState.value.rows.map { it.label })
    }

    @Test
    fun aListThatDoesNotDecodeShowsItsErrorRatherThanTheDownloads() = runTest {
        answers += { throw SerializationException("id is not a number") }

        val model = viewModel()
        model.onAction(SharePickerAction.Kind(MessageKind.CHAPTER))
        model.onAction(SharePickerAction.Book(Book))
        advanceUntilIdle()

        assertEquals(emptyList<ShareChoice>(), model.uiState.value.rows)
        assertNotNull(model.uiState.value.error)
    }

    @Test
    fun aRetryFetchesTheListThatFailed() = runTest {
        answers += { throw SerializationException("id is not a number") }

        val model = viewModel()
        model.onAction(SharePickerAction.Kind(MessageKind.CHAPTER))
        model.onAction(SharePickerAction.Book(Book))
        advanceUntilIdle()
        model.onAction(SharePickerAction.Retry)
        advanceUntilIdle()

        assertNull(model.uiState.value.error)
        assertEquals(12, model.uiState.value.rows.size)
    }
}
