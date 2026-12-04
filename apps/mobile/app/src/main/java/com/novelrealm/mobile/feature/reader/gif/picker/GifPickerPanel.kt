package com.novelrealm.mobile.feature.reader.gif.picker

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.feature.reader.gif.grid.GifPickerSheet
import com.novelrealm.mobile.feature.reader.overlay.ScrimmedSheet

/**
 * The GIF picker of a composer, laid over the composer that opened it, which receives the GIF picked. The comments and
 * the passages each show theirs, one at a time, over one ViewModel: each opening starts afresh on the trending GIFs.
 */
@Composable
internal fun BoxScope.GifPickerPanel(
    visible: Boolean,
    onPick: (GifResponse) -> Unit,
    onClose: () -> Unit,
    viewModel: GifPickerViewModel = viewModel(factory = GifPickerViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(visible) {
        if (visible) viewModel.onAction(GifPickerAction.Open)
    }

    ScrimmedSheet(visible = visible, onDismiss = onClose) {
        GifPickerSheet(
            uiState = uiState,
            onAction = { action ->
                when (action) {
                    is GifPickerAction.Pick -> onPick(action.gif)
                    GifPickerAction.Close -> onClose()
                    else -> viewModel.onAction(action)
                }
            },
        )
    }
}
