package com.novelrealm.mobile.core.designsystem.hidingheader

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import com.novelrealm.mobile.core.designsystem.gesture.TouchExploration
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * How far a bottom bar has left, from 0, shown, to 1, hidden, as X's leaves with the header of its timeline: a screen
 * whose header slides away with its list lets the bar [follow] that header, and gives it back with [release] when it
 * leaves. The bar reads [hidden] where it is laid out, so both move in the same frame.
 */
@Stable
class NrHidingBarState {
    private var header by mutableStateOf<NrHidingHeaderState?>(null)

    val hidden: Float
        get() = header?.takeIf { it.heightPx > 0f }?.let { abs(it.offset) / it.heightPx }?.coerceIn(0f, 1f) ?: 0f

    fun follow(header: NrHidingHeaderState) {
        this.header = header
    }

    fun release(header: NrHidingHeaderState) {
        if (this.header === header) this.header = null
    }
}

@Composable
fun rememberNrHidingBarState(): NrHidingBarState = remember { NrHidingBarState() }

/**
 * A bottom bar that slides down out of its place by the share [hidden] gives. Its room shrinks with it, so the page
 * above grows downwards and keeps its scroll, and it is clipped, so it slides under the edge of the screen rather than
 * over the system's navigation. While touch exploration runs it stays, so that TalkBack always reaches it.
 */
@Composable
fun NrHidingBar(hidden: () -> Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val explored = TouchExploration.active(LocalContext.current)

    Box(modifier.clipToBounds().layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val share = if (explored) 0f else hidden().coerceIn(0f, 1f)
        val height = (placeable.height * (1f - share)).roundToInt().coerceAtLeast(constraints.minHeight)

        layout(placeable.width, height) { placeable.place(0, 0) }
    }) {
        content()
    }
}
