package com.novelrealm.mobile.core.designsystem.pager

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity

/**
 * How far a collapsing header has scrolled away, in pixels: [offset] goes from 0, the header in full, to `-range`,
 * the tabs pinned under the bar. The lists of the pages scroll only once the header is gone, and bring it back only
 * from their top.
 */
@Stable
class NrCollapsingState(initialOffset: Float = 0f) {
    var offset by mutableFloatStateOf(initialOffset)
        private set

    var range by mutableFloatStateOf(0f)
        internal set

    val fraction: Float get() = if (range <= 0f) 0f else (-offset / range).coerceIn(0f, 1f)

    val collapsed: Boolean get() = range > 0f && offset <= -range

    /** Moves the header by [delta] within its range and answers the part it used. */
    fun consume(delta: Float): Float {
        val next = (offset + delta).coerceIn(-range, 0f)
        val used = next - offset
        offset = next

        return used
    }

    suspend fun expand() {
        AnimationState(offset).animateTo(0f) { consume(value - offset) }
    }

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (available.y < 0f) Offset(0f, consume(available.y)) else Offset.Zero

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
            if (available.y > 0f) Offset(0f, consume(available.y)) else Offset.Zero

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (available.y <= 0f || offset >= 0f) return Velocity.Zero

            var last = 0f
            AnimationState(0f, available.y).animateDecay(exponentialDecay()) {
                val used = consume(value - last)
                last = value

                if (used == 0f) cancelAnimation()
            }

            return available
        }
    }

    companion object {
        val Saver: Saver<NrCollapsingState, Float> = Saver({ it.offset }, { NrCollapsingState(it) })
    }
}

@Composable
fun rememberNrCollapsingState(vararg keys: Any?): NrCollapsingState =
    rememberSaveable(*keys, saver = NrCollapsingState.Saver) { NrCollapsingState() }
