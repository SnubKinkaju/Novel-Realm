package com.novelrealm.mobile.app.statebanner

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.app.downloadedonly.DownloadedOnlyViewModel
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable

private enum class PanelSlot { Banners, Content }

/**
 * The strips of the app's states over [content], which then has no status bar left to pad under them. An [immersive]
 * screen, the reader, draws none, as Mihon's reader has none; the kit still reads the network for its screens.
 */
@Composable
internal fun AppStatePanel(
    immersive: Boolean,
    modifier: Modifier = Modifier,
    viewModel: DownloadedOnlyViewModel = viewModel(factory = DownloadedOnlyViewModel.Factory),
    content: @Composable () -> Unit,
) {
    val modes by viewModel.uiState.collectAsStateWithLifecycle()
    val offlineStrip = !networkAvailable() && !immersive
    val downloadedOnlyStrip = modes.downloadedOnly && !immersive

    SubcomposeLayout(modifier) { constraints ->
        val banners = subcompose(PanelSlot.Banners) {
            AppStateBanners(offlineStrip, downloadedOnlyStrip, privateReading = modes.privateReading && !immersive)
        }
            .map { it.measure(constraints.copy(minHeight = 0)) }
        val top = banners.maxOfOrNull { it.height } ?: 0
        val covered = top.toDp()
        val below = constraints.copy(minHeight = (constraints.minHeight - top).coerceAtLeast(0),
            maxHeight = (constraints.maxHeight - top).coerceAtLeast(0))
        val body = subcompose(PanelSlot.Content) {
            Box(Modifier.consumeWindowInsets(PaddingValues(top = covered))) {
                content()
            }
        }.map { it.measure(below) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            body.forEach { it.place(0, top) }
            banners.forEach { it.place(0, 0) }
        }
    }
}
