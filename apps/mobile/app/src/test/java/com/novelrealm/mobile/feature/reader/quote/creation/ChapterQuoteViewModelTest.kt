package com.novelrealm.mobile.ui.reader.quote

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.passage.FakeQuoteApi
import com.novelrealm.mobile.data.remote.dto.passage.CreateQuoteRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteDto
import com.novelrealm.mobile.data.repository.passage.QuoteRepository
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

    private val requests = mutableListOf<CreateQuoteRequestDto>()
    private val chapterIds = mutableListOf<Long>()
    private var failure: Exception? = null
    private var gate: CompletableDeferred<Unit>? = null

    private val quoteApi = FakeQuoteApi().apply {
        onCreate = { chapterId, body ->
            chapterIds += chapterId
            requests += body
            gate?.await()
            failure?.let { throw it }
            QuoteDto(id = 1L, novelId = 1L, chapterId = chapterId)
        }
    }

    private val viewModel = ChapterQuoteViewModel(CHAPTER_ID, QuoteRepository(quoteApi))

    @Test
    fun startOpensThePanelOnTheBlockAndCancelClosesIt() = runTest {
        viewModel.state.test {
            assertEquals(ChapterQuoteUiState(), awaitItem())

            viewModel.start(BLOCK_INDEX, BLOCK_TEXT)
            assertEquals(ChapterQuoteUiState(blockIndex = BLOCK_INDEX, blockText = BLOCK_TEXT), awaitItem())

            viewModel.cancel()
            assertEquals(ChapterQuoteUiState(), awaitItem())
        }
    }

    @Test
    fun saveWithoutAnOpenPanelLeavesTheStateUnchanged() = runTest {
        viewModel.state.test {
            assertEquals(ChapterQuoteUiState(), awaitItem())

            viewModel.save(startOffset = 0, endOffset = BLOCK_TEXT.length)
            expectNoEvents()
        }

        assertEquals(emptyList<CreateQuoteRequestDto>(), requests)
    }

    @Test
    fun saveSendsTheBoundsInTheBlockThenClosesThePanelWithAConfirmation() = runTest {
        viewModel.start(BLOCK_INDEX, BLOCK_TEXT)

        viewModel.save(START_OFFSET, END_OFFSET)

        assertEquals(listOf(CreateQuoteRequestDto(BLOCK_INDEX, START_OFFSET, END_OFFSET)), requests)
        assertEquals(listOf(CHAPTER_ID), chapterIds)
        assertEquals(ChapterQuoteUiState(confirmation = "Citation ajoutée à ta collection"), viewModel.state.value)
    }

    @Test
    fun aFailedSaveKeepsThePanelOpenWithTheError() = runTest {
        failure = IOException()
        viewModel.start(BLOCK_INDEX, BLOCK_TEXT)

        viewModel.save(START_OFFSET, END_OFFSET)

        val expected = ChapterQuoteUiState(blockIndex = BLOCK_INDEX, blockText = BLOCK_TEXT, error = NETWORK_ERROR)
        assertEquals(expected, viewModel.state.value)
    }

    @Test
    fun aSaveInProgressIgnoresAnotherSave() = runTest {
        val answer = CompletableDeferred<Unit>()
        gate = answer
        viewModel.start(BLOCK_INDEX, BLOCK_TEXT)

        viewModel.save(START_OFFSET, END_OFFSET)
        assertEquals(true, viewModel.state.value.isSaving)
        viewModel.save(0, BLOCK_TEXT.length)
        answer.complete(Unit)

        assertEquals(1, requests.size)
    }
}
