package com.novelrealm.mobile.feature.reader.gif.picker

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.core.ui.gif.GifRatioCache
import com.novelrealm.mobile.feature.reader.gif.grid.GifPickerSheet

/** The part of the screen the sheet takes, leaving above it a strip of the screen behind to tap to close it. */
private const val SHEET_HEIGHT = 0.88f

/**
 * The GIF picker, in a sheet of its own over the screen or over the composer that opened it: a drag down, a tap above
 * it or Back closes it, and the composer under it keeps its draft.
 */
@Composable
internal fun GifPickerPanel(visible: Boolean, onPick: (GifResponse) -> Unit, onClose: () -> Unit) {
    if (visible) AdaptiveSheet(onClose) {
        GifPickerContentPanel(onPick, Modifier.fillMaxHeight(SHEET_HEIGHT))
    }
}

/** The same picker over a conversation, which the messages open through the navigation of the app. */
@NonRestartableComposable
@Composable
internal fun BoxScope.MessageGifPickerScreen(visible: Boolean, pick: (GifResponse) -> Unit, close: () -> Unit) {
    GifPickerPanel(visible, pick, close)
}

@Composable
private fun GifPickerContentPanel(onPick: (GifResponse) -> Unit, modifier: Modifier = Modifier,
    viewModel: GifPickerViewModel = viewModel(factory = GifPickerViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pick by rememberUpdatedState(onPick)
    val onAction = remember(viewModel) {
        { action: GifPickerAction ->
            if (action is GifPickerAction.Pick) {
                val gif = action.gif

                GifRatioCache.record(gif.url, gif.width.toFloat(), gif.height.toFloat())
                pick(gif)
            } else {
                viewModel.onAction(action)
            }
        }
    }

    SideEffect(Unit) { viewModel.onAction(GifPickerAction.Open) }
    GifPickerSheet(state, onAction, modifier)
}
