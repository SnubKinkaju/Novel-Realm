package com.novelrealm.mobile.feature.reader.quote.creation

import app.cash.turbine.test
import com.novelrealm.client.model.CreateQuoteRequest
import com.novelrealm.mobile.core.data.passage.FakeQuoteApi
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.passage.quote
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val CHAPTER_ID = 7L
private const val BLOCK_INDEX = 3
private const val BLOCK_TEXT = "Il pleuvait sur la ville."
private const val START_OFFSET = 3
private const val END_OFFSET = 11
private const val NETWORK_ERROR = "Impossible de joindre le serveur. Vérifie ta connexion."

class ChapterQuoteViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val requests = mutableListOf<CreateQuoteRequest>()
    private val chapterIds = mutableListOf<Long>()
    private var failure: Exception? = null
    private var gate: CompletableDeferred<Unit>? = null

    private val quoteApi = FakeQuoteApi().apply {
        onCreate = { chapterId, body ->
            chapterIds += chapterId
            requests += body
            gate?.await()
            failure?.let { throw it }
            quote(id = 1L, novelId = 1L, chapterId = chapterId)
        }
    }

    private val viewModel = ChapterQuoteViewModel(CHAPTER_ID, QuoteRepository(quoteApi))

    @Test
    fun startOpensThePanelOnTheBlockAndCancelClosesIt() = runTest {
        viewModel.uiState.test {
            assertEquals(ChapterQuoteUiState(), awaitItem())

            viewModel.onAction(ChapterQuoteAction.Start(BLOCK_INDEX, BLOCK_TEXT))
            assertEquals(ChapterQuoteUiState(blockIndex = BLOCK_INDEX, blockText = BLOCK_TEXT), awaitItem())

            viewModel.onAction(ChapterQuoteAction.Cancel)
            assertEquals(ChapterQuoteUiState(), awaitItem())
        }
    }

    @Test
    fun saveWithoutAnOpenPanelLeavesTheStateUnchanged() = runTest {
        viewModel.uiState.test {
            assertEquals(ChapterQuoteUiState(), awaitItem())

            viewModel.onAction(ChapterQuoteAction.Save(startOffset = 0, endOffset = BLOCK_TEXT.length))
            expectNoEvents()
        }

        assertEquals(emptyList<CreateQuoteRequest>(), requests)
    }

    @Test
    fun saveSendsTheBoundsInTheBlockThenClosesThePanelWithAConfirmation() = runTest {
        viewModel.onAction(ChapterQuoteAction.Start(BLOCK_INDEX, BLOCK_TEXT))

        viewModel.onAction(ChapterQuoteAction.Save(START_OFFSET, END_OFFSET))

        val request = CreateQuoteRequest(blockIndex = BLOCK_INDEX, endOffset = END_OFFSET, startOffset = START_OFFSET)
        assertEquals(listOf(request), requests)
        assertEquals(listOf(CHAPTER_ID), chapterIds)
        assertEquals(ChapterQuoteUiState(confirmation = "Citation ajoutée à ta collection"), viewModel.uiState.value)
    }

    @Test
    fun aFailedSaveKeepsThePanelOpenWithTheError() = runTest {
        failure = IOException()
        viewModel.onAction(ChapterQuoteAction.Start(BLOCK_INDEX, BLOCK_TEXT))

        viewModel.onAction(ChapterQuoteAction.Save(START_OFFSET, END_OFFSET))

        val expected = ChapterQuoteUiState(blockIndex = BLOCK_INDEX, blockText = BLOCK_TEXT, error = NETWORK_ERROR)
        assertEquals(expected, viewModel.uiState.value)
    }

    @Test
    fun aSaveInProgressIgnoresAnotherSave() = runTest {
        val answer = CompletableDeferred<Unit>()
        gate = answer
        viewModel.onAction(ChapterQuoteAction.Start(BLOCK_INDEX, BLOCK_TEXT))

        viewModel.onAction(ChapterQuoteAction.Save(START_OFFSET, END_OFFSET))
        assertEquals(true, viewModel.uiState.value.isSaving)
        viewModel.onAction(ChapterQuoteAction.Save(0, BLOCK_TEXT.length))
        answer.complete(Unit)

        assertEquals(1, requests.size)
    }
}
