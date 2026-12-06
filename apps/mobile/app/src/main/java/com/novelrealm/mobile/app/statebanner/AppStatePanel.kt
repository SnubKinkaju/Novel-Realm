package com.novelrealm.mobile.app.statebanner

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.app.downloadedonly.DownloadedOnlyViewModel
import com.novelrealm.mobile.core.designsystem.frame.LocalNetworkOffline
import com.novelrealm.mobile.core.ui.connectivity.networkAvailable

private enum class PanelSlot { Banners, Content }

/**
 * The strips of the app's states over [content], which then has no status bar left to pad under them. An [immersive]
 * screen, the reader, draws none, as Mihon's reader has none; its screens still know the device is offline.
 */
@Composable
internal fun AppStatePanel(
    immersive: Boolean,
    modifier: Modifier = Modifier,
    viewModel: DownloadedOnlyViewModel = viewModel(factory = DownloadedOnlyViewModel.Factory),
    content: @Composable () -> Unit,
) {
    val downloadedOnly by viewModel.uiState.collectAsStateWithLifecycle()
    val offline = !networkAvailable()
    val offlineStrip = offline && !immersive
    val downloadedOnlyStrip = downloadedOnly && !immersive

    SubcomposeLayout(modifier) { constraints ->
        val banners = subcompose(PanelSlot.Banners) { AppStateBanners(offlineStrip, downloadedOnlyStrip) }
            .map { it.measure(constraints.copy(minHeight = 0)) }
        val top = banners.maxOfOrNull { it.height } ?: 0
        val covered = top.toDp()
        val below = constraints.copy(minHeight = (constraints.minHeight - top).coerceAtLeast(0),
            maxHeight = (constraints.maxHeight - top).coerceAtLeast(0))
        val body = subcompose(PanelSlot.Content) {
            Box(Modifier.consumeWindowInsets(PaddingValues(top = covered))) {
                CompositionLocalProvider(LocalNetworkOffline provides offline, content = content)
            }
        }.map { it.measure(below) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            body.forEach { it.place(0, top) }
            banners.forEach { it.place(0, 0) }
        }
    }
}
