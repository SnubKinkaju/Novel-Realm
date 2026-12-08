package com.novelrealm.mobile.feature.novel.download

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
internal fun NovelDownloadPanel(
    model: NovelDownloadViewModel = viewModel(factory = NovelDownloadViewModel.Factory),
    content: @Composable (NovelDownloadUiState, (NovelDownloadAction) -> Unit) -> Unit) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val send: (NovelDownloadAction) -> Unit = remember(model) { { action -> model.onAction(action) } }

    content(state, send)
}
