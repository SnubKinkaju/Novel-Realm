// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.statebanner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.padding

private data class StripLook(val text: String, val container: Color, val content: Color)

/**
 * Mihon's AppStateBanners, from the top down: offline, then downloaded only. Each strip stacks under the previous one,
 * and the first shown also takes the height of the status bar, which it leaves the colour of the page, so a strip stays
 * as thin as Mihon's.
 */
@Composable
internal fun AppStateBanners(offline: Boolean, downloadedOnly: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val strips = listOf(
        offline to StripLook(stringResource(R.string.app_state_offline_label), colors.inverseSurface,
            colors.inverseOnSurface),
        downloadedOnly to StripLook(stringResource(R.string.app_state_downloaded_only_label), colors.tertiary,
            colors.onTertiary),
    )

    val statusBars = WindowInsets.statusBars

    SubcomposeLayout(modifier) { constraints ->
        val statusTop = statusBars.getTop(this)
        var height = 0
        val placed = strips.mapIndexed { slot, (shown, look) ->
            val above = height
            val top = (statusTop - above).coerceAtLeast(0)
            val measured = subcompose(slot) {
                AnimatedVisibility(shown, enter = expandVertically(), exit = shrinkVertically()) {
                    StateStrip(look, top)
                }
            }.map { it.measure(constraints.copy(minHeight = 0)) }

            height += measured.maxOfOrNull { it.height } ?: 0

            above to measured
        }

        layout(constraints.maxWidth, height) {
            placed.forEach { (y, measured) -> measured.forEach { it.place(0, y) } }
        }
    }
}

@Composable
private fun StateStrip(look: StripLook, statusTop: Int) {
    Text(look.text, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets(top = statusTop)).background(look.container)
        .padding(MaterialTheme.padding.extraSmall).semantics { liveRegion = LiveRegionMode.Polite },
        color = look.content, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
}
