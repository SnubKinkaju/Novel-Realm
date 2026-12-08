package com.novelrealm.mobile.feature.library.download

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
internal fun LibraryDownloadPanel(
    model: LibraryDownloadViewModel = viewModel(factory = LibraryDownloadViewModel.Factory),
    content: @Composable (LibraryDownloadUiState, (LibraryDownloadAction) -> Unit) -> Unit) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val send: (LibraryDownloadAction) -> Unit = remember(model) { { action -> model.onAction(action) } }

    content(state, send)
}
