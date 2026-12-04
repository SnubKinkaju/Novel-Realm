package com.novelrealm.mobile.core.ui.novel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

private const val PRESSED_SCALE = 0.95f
private const val RESTING_SCALE = 1f
private val CARD_CORNER = 10.dp

/**
 * What a grid card shows. [statusLabel] is already translated and shows no pill when null; [readFraction] (0 to 1)
 * shows no progress bar when null; [inLibrary] marks a novel the reader already follows.
 */
@Immutable
data class NovelGridCard(
    val title: String,
    val coverUrl: String?,
    val author: String? = null,
    val statusLabel: String? = null,
    val unreadCount: Long = 0,
    val readFraction: Float? = null,
    val inLibrary: Boolean = false,
)

/**
 * What a grid card does. Given [onToggleLibrary], the heart shows on every card, filled or outlined, and toggles the
 * follow without opening the novel; without it, the heart only marks a novel already in the library.
 */
data class NovelGridActions(
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null,
    val onToggleLibrary: (() -> Unit)? = null,
)

@Composable
fun NovelGridItem(
    card: NovelGridCard,
    actions: NovelGridActions,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(CARD_CORNER)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) PRESSED_SCALE else RESTING_SCALE,
        label = "coverPressScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .cardGestures(actions) { pressed = it },
    ) {
        NovelCover(
            coverUrl = card.coverUrl,
            contentDescription = card.title,
            modifier = Modifier.fillMaxWidth(),
            frame = CoverFrame(shape = shape),
        )

        CaptionShade(Modifier.matchParentSize())
        CardCaption(card, Modifier.align(Alignment.BottomStart))
        UnreadBadge(card.unreadCount, Modifier.align(Alignment.TopEnd))
        LibraryHeart(card.inLibrary, actions.onToggleLibrary, Modifier.align(Alignment.TopStart))
        ReadingProgressBar(card.readFraction, Modifier.align(Alignment.BottomStart))
    }
}

/**
 * The long press goes through `detectTapGestures` rather than `combinedClickable`, still experimental: this project
 * already crashed with a `NoSuchMethodError` from mismatched Compose versions. `pointerInput` shows no ripple, so
 * [onPressChange] drives the press animation instead.
 */
private fun Modifier.cardGestures(actions: NovelGridActions, onPressChange: (Boolean) -> Unit): Modifier {
    val onLongClick = actions.onLongClick ?: return clickable(onClick = actions.onClick)

    return pointerInput(actions.onClick, onLongClick) {
        detectTapGestures(
            onPress = {
                onPressChange(true)
                tryAwaitRelease()
                onPressChange(false)
            },
            onTap = { actions.onClick() },
            onLongPress = { onLongClick() },
        )
    }
}
