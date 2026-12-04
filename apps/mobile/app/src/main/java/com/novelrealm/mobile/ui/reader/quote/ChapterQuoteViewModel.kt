package com.novelrealm.mobile.ui.reader.quote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.passage.QuoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SAVED_CONFIRMATION = "Citation ajoutée à ta collection"

data class ChapterQuoteUiState(
    /** The block being quoted; `null` when no sheet is open. */
    val blockIndex: Int? = null,
    val blockText: String = "",
    val isSaving: Boolean = false,
    val error: String? = null,
    val confirmation: String? = null,
)

/**
 * Creates a quote from the reader. Kept apart from the comments of the chapter: quoting is private and commenting
 * public, and one state for both would make each know the rules of the other.
 */
class ChapterQuoteViewModel(
    private val chapterId: Long,
    private val quoteRepository: QuoteRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ChapterQuoteUiState())
    val state: StateFlow<ChapterQuoteUiState> = mutableState.asStateFlow()

    fun start(blockIndex: Int, blockText: String) {
        mutableState.value = ChapterQuoteUiState(blockIndex = blockIndex, blockText = blockText)
    }

    fun cancel() {
        mutableState.value = ChapterQuoteUiState()
    }

    fun confirmationShown() = mutableState.update { it.copy(confirmation = null) }

    /**
     * Sends only coordinates: the server extracts the text from the chapter, so a quote cannot hold anything but what
     * is written there. On failure the sheet stays open, keeping the selection the reader adjusted.
     */
    fun save(startOffset: Int, endOffset: Int) {
        val current = mutableState.value
        val blockIndex = current.blockIndex ?: return
        if (current.isSaving) return

        mutableState.update { it.copy(isSaving = true, error = null) }

        viewModelScope.launch {
            when (val result = quoteRepository.create(chapterId, blockIndex, startOffset, endOffset)) {
                is ApiResult.Success -> mutableState.value = ChapterQuoteUiState(confirmation = SAVED_CONFIRMATION)
                is ApiResult.Error -> mutableState.update { it.copy(isSaving = false, error = result.userMessage()) }
            }
        }
    }
}
