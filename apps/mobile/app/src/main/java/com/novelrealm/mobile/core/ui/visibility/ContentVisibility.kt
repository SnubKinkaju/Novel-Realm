package com.novelrealm.mobile.core.ui.visibility

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.lifecycle.compose.LifecycleResumeEffect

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

    return onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }
}
