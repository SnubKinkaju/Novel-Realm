package com.novelrealm.mobile.feature.reader.quote.creation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SAVED_CONFIRMATION = "Citation ajoutée à ta collection"

/** The key of the quote of a chapter: changing chapter brings a fresh sheet. */
internal fun quotesKey(chapterId: Long): String = "quotes-$chapterId"

/**
 * Creates a quote from the reader. Kept apart from the comments of the chapter: quoting is private and commenting
 * public, and one state for both would make each know the rules of the other, hence its own ViewModel rather than the
 * passage's.
 */
class ChapterQuoteViewModel(
    private val chapterId: Long,
    private val quoteRepository: QuoteRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(ChapterQuoteUiState())
    val uiState: StateFlow<ChapterQuoteUiState> = mutableUiState.asStateFlow()

    fun onAction(action: ChapterQuoteAction) {
        when (action) {
            is ChapterQuoteAction.Start ->
                mutableUiState.value = ChapterQuoteUiState(blockIndex = action.blockIndex, blockText = action.blockText)
            ChapterQuoteAction.Cancel -> mutableUiState.value = ChapterQuoteUiState()
            ChapterQuoteAction.ConfirmationShown -> mutableUiState.update { it.copy(confirmation = null) }
            is ChapterQuoteAction.Save -> save(action.startOffset, action.endOffset)
        }
    }

    private fun save(startOffset: Int, endOffset: Int) {
        val current = mutableUiState.value
        val blockIndex = current.blockIndex ?: return

        if (current.isSaving) return

        mutableUiState.update { it.copy(isSaving = true, error = null) }

        viewModelScope.launch {
            when (val result = quoteRepository.create(chapterId, blockIndex, startOffset, endOffset)) {
                is ApiResult.Success -> mutableUiState.value = ChapterQuoteUiState(confirmation = SAVED_CONFIRMATION)
                is ApiResult.Error -> mutableUiState.update { it.copy(isSaving = false, error = result.userMessage()) }
            }
        }
    }

    companion object {
        fun factory(chapterId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChapterQuoteViewModel(chapterId, appContainer().quoteRepository) }
        }
    }
}
