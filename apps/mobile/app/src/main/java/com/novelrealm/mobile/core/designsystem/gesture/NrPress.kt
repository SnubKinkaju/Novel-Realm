package com.novelrealm.mobile.core.designsystem.gesture

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics

@Composable
internal fun Modifier.nrPress(actions: NrPressActions, source: MutableInteractionSource =
    remember { MutableInteractionSource() }): Modifier {
    val hold by rememberUpdatedState(actions.onHold)
    val haptics = rememberNrHaptics()
    val target = Modifier.clickable(source, ripple(), role = Role.Button, onClickLabel = actions.clickLabel,
        onClick = actions.onClick)
    if (actions.onHold == null) return then(target)

    return onPreviewKeyEvent { event ->
        val menu = event.key == Key.Menu || event.key == Key.F10 && event.isShiftPressed

        if (menu && event.type == KeyEventType.KeyUp) hold?.invoke()
        menu
    }.then(target).semantics {
        onLongClick(actions.holdLabel) { hold?.invoke(); true }
    }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()

            if (awaitLongPressOrCancellation(down.id) != null) {
                haptics.longPress()
                hold?.invoke()
                waitForUpOrCancellation()?.consume()
            }
        }
    }
}
