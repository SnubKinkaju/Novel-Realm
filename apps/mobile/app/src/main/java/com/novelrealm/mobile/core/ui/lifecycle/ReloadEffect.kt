package com.novelrealm.mobile.core.ui.lifecycle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * The one way a screen reads its data again when the member comes back to it: [onStart] runs on each start of the
 * screen, back from another screen, from the background or after a rotation. With [returnsOnly], the first start is
 * left out, for a screen whose ViewModel loads in its init; the flag survives the screen leaving the composition while
 * another screen covers it.
 */
@Composable
fun ReloadEffect(returnsOnly: Boolean = false, onStart: () -> Unit) {
    var started by rememberSaveable { mutableStateOf(false) }
    val latest by rememberUpdatedState(onStart)

    LifecycleStartEffect(Unit) {
        if (started || !returnsOnly) latest()

        started = true
        onStopOrDispose {}
    }
}
