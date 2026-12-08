package com.novelrealm.mobile.feature.reader.quote.toolbar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

private const val APPEAR_DELAY_MILLIS = 90L
private const val HIDE_MILLIS = 110

/**
 * Store toolbar placement in chapter coordinates so scrolling follows the text without starting a placement animation.
 */
@Stable
internal class ToolbarMotion {
    val appearance = Animatable(0f)

    val position = Animatable(Offset.Zero, Offset.VectorConverter)

    var above by mutableStateOf(true)
        private set

    suspend fun show(visible: Boolean, animated: Boolean) {
        when {
            !animated -> appearance.snapTo(if (visible) 1f else 0f)
            visible -> {
                delay(APPEAR_DELAY_MILLIS)
                appearance.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 520f))
            }
            else -> appearance.animateTo(0f, tween(HIDE_MILLIS))
        }
    }

    suspend fun follow(placements: Flow<ToolbarPlacement>, scroll: () -> Float, animated: Boolean) {
        placements.collectLatest { placement ->
            val target = placement.offset + Offset(0f, scroll())
            above = placement.above

            if (appearance.value == 0f || !animated) {
                position.snapTo(target)
            } else {
                position.animateTo(target, spring(dampingRatio = 0.86f, stiffness = 520f))
            }
        }
    }
}
