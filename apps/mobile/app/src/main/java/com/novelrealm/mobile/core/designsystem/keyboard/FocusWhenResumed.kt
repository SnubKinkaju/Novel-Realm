package com.novelrealm.mobile.core.designsystem.keyboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed

/**
 * Gives [focus], and the keyboard with it, once [asked] and the screen of the field is resumed, then runs [onFocus].
 * A screen that opens is resumed when its entrance ends: the keyboard rises over the screen in place, instead of
 * starting its window, its connection and the slide of its insets, which lays out the whole screen at every frame,
 * during the first frames of the entrance. On a screen already open, the field takes the focus at once.
 */
@Composable
fun FocusWhenResumed(focus: FocusRequester, asked: Boolean = true, onFocus: () -> Unit = {}) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val keyboard = LocalSoftwareKeyboardController.current
    val focused by rememberUpdatedState(onFocus)

    LaunchedEffect(asked, lifecycle) {
        if (asked) lifecycle.withResumed {
            focus.requestFocus()
            keyboard?.show()
            focused()
        }
    }
}
