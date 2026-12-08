package com.novelrealm.mobile.core.ui.visibility

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Runs [onVisible] once part of the element shows in the window and the screen is resumed, and again at each return
 * to it. The visibility comes from the rectangles Compose tracks for the whole window: a scroll that moves the element
 * calls nothing here until it shows or hides.
 */
@Composable
fun Modifier.onContentVisible(content: Any, onVisible: (() -> Unit)?): Modifier {
    if (onVisible == null) return this

    var visible by remember { mutableStateOf(false) }
    val currentOnVisible by rememberUpdatedState(onVisible)

    if (visible) {
        LifecycleResumeEffect(content) {
            currentOnVisible()
            onPauseOrDispose {}
        }
    }

    return onVisibilityChanged(minFractionVisible = 0f) { visible = it }
}
