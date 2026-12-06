package com.novelrealm.mobile.feature.reader.quote.creation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteRange
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteSelectionState
import com.novelrealm.mobile.feature.reader.quote.selection.rememberQuoteSelectionState

@Composable
internal fun NrAppearance.QuotePanel(
    chapter: QuoteChapter,
    onCreateCard: (String, QuoteRange) -> Unit,
    viewModel: ChapterQuoteViewModel = viewModel(
        key = quotesKey(chapter.id),
        factory = ChapterQuoteViewModel.factory(chapter.id),
    ),
    content: @Composable (QuoteSelectionState) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selection = rememberQuoteSelectionState(chapter.blocks, state, viewModel::onAction, onCreateCard)
    QuoteMotionEffect(selection, motion)
    content(selection)
}
