// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.refresh

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.pullToRefreshIndicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val STATIC_ARC = 0.75f

/** What a pull refreshes, and where its indicator sits when a bar covers the top of the content. */
data class PullRefreshSpec(
    val refreshing: Boolean,
    val enabled: Boolean,
    val onRefresh: () -> Unit,
    val indicatorPadding: PaddingValues = PaddingValues(0.dp),
)

/** The one pull-to-refresh of the kit: Mihon's indicator, and in reduced motion the same disc with a still arc. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRefresh(
    spec: PullRefreshSpec,
    modifier: Modifier = Modifier,
    owner: NrAppearance = materialAppearance(),
    content: @Composable () -> Unit,
) {
    val state = rememberPullToRefreshState()
    Box(modifier.pullToRefresh(spec.refreshing, state, spec.enabled, onRefresh = spec.onRefresh)) {
        val indicator = Modifier.align(Alignment.TopCenter).padding(spec.indicatorPadding)
        content()

        if (owner.motion == NrMotion.Full) {
            PullToRefreshDefaults.Indicator(state, spec.refreshing, indicator,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            StillIndicator(state, spec.refreshing, indicator)
        }
    }
}

/** Mihon's disc, placed by the pull as with full motion, holding an arc that follows the finger, then rests. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StillIndicator(state: PullToRefreshState, refreshing: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val disc = modifier.pullToRefreshIndicator(state, refreshing, containerColor = colors.surfaceVariant)

    Box(disc, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { STATIC_ARC * if (refreshing) 1f else state.distanceFraction.coerceIn(0f, 1f) },
            modifier = Modifier.size(NrSize.iconMeta),
            color = colors.onSurfaceVariant,
            strokeWidth = NrLayout.focusStroke,
            trackColor = Color.Transparent,
        )
    }
}
