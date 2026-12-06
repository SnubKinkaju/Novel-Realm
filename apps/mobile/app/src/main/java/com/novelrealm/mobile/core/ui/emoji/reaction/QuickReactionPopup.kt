package com.novelrealm.mobile.core.ui.emoji.reaction

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.novelrealm.mobile.core.designsystem.motion.rememberReducedMotion
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionTarget

private const val ENTER_SCALE = 0.6f
private const val ENTER_DAMPING = 0.6f
private const val ENTER_STIFFNESS = 500f

/**
 * A quick bar to open: where it points (null points at the composable that holds it), what it reacts to, and what
 * "+" and a dismissal do.
 */
@Immutable
data class QuickReactionRequest(
    val anchor: ReactionAnchor?,
    val target: ReactionTarget,
    val onMore: () -> Unit,
    val onDismiss: () -> Unit,
)

/**
 * The quick bar floating over the content, never pushing it: it pops in above its anchor, and a tap outside or Back
 * closes it without reaching what lies below, so that closing it does not also toggle the reader's bars.
 */
@Composable
fun QuickReactionPopup(request: QuickReactionRequest, palette: ReactionPalette, modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    val visible = remember { MutableTransitionState(reducedMotion).apply { targetState = true } }
    val enter = if (reducedMotion) {
        EnterTransition.None
    } else {
        scaleIn(spring(ENTER_DAMPING, ENTER_STIFFNESS), initialScale = ENTER_SCALE) + fadeIn()
    }

    val target = request.target.copy(onPick = { emoji ->
        request.onDismiss()
        request.target.onPick(emoji)
    })

    Popup(
        popupPositionProvider = rememberReactionPopupPosition(request.anchor),
        onDismissRequest = request.onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(visibleState = visible, enter = enter) {
            QuickReactionStrip(palette, target, onMore = {
                request.onDismiss()
                request.onMore()
            }, modifier = modifier)
        }
    }
}
