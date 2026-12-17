package com.novelrealm.mobile.feature.reader.swipe

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.designsystem.spacing.NrReadingGeometry

private val SwipeThreshold = NrReadingGeometry.swipeThreshold
private val SwipeMaxTravel = NrReadingGeometry.swipeTravel

/** The share of the finger's travel the text follows towards a side with no chapter: it barely gives, like a band. */
private const val MISSING_CHAPTER_RESISTANCE = 0.12f

enum class SwipeDirection { PREVIOUS, NEXT }

data class ChapterSwipe(
    /** Off while a panel is open: its own gestures, such as sliders and typing, must not change chapter. */
    val enabled: Boolean,
    val previous: Chapter?,
    val next: Chapter?,
    /** The colour of the reader's text, which the hint takes. */
    val foreground: Color,
    val onOpen: (SwipeDirection) -> Unit,
)

/**
 * The horizontal offset of the page while the reader swipes, as a plain state written synchronously by the gesture.
 * An `Animatable` driven by one coroutine per drag event lets a late write land after the reset and leaves the text
 * askew; the screen animates this target instead, with `snap()` during the gesture and `spring()` on release.
 */
@Stable
class ChapterSwipeState(val thresholdPx: Float, private val maxTravelPx: Float) {

    var target by mutableFloatStateOf(0f)
        private set

    var isDragging by mutableStateOf(false)
        private set

    fun drag(delta: Float, hasPrevious: Boolean, hasNext: Boolean) {
        val towardsExistingChapter = if (delta < 0) hasNext else hasPrevious
        val applied = if (towardsExistingChapter) delta else delta * MISSING_CHAPTER_RESISTANCE

        isDragging = true
        target = (target + applied).coerceIn(-maxTravelPx, maxTravelPx)
    }

    /** The page always comes back straight, even when the chapter changes, so that the text is never left shifted. */
    fun release(hasPrevious: Boolean, hasNext: Boolean): SwipeDirection? {
        val direction = when {
            target <= -thresholdPx && hasNext -> SwipeDirection.NEXT
            target >= thresholdPx && hasPrevious -> SwipeDirection.PREVIOUS
            else -> null
        }

        reset()

        return direction
    }

    fun reset() {
        isDragging = false
        target = 0f
    }
}

@Composable
fun rememberChapterSwipeState(): ChapterSwipeState {
    val density = LocalDensity.current

    return remember(density) {
        with(density) { ChapterSwipeState(SwipeThreshold.toPx(), SwipeMaxTravel.toPx()) }
    }
}
