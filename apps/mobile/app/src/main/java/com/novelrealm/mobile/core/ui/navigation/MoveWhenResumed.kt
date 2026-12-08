package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed

/**
 * Runs [move] once [asked] turns true and the screen is resumed. A screen that leaves on its own once a save ends
 * waits for that while it opens or while the app is in the background, since an [EntryNavigator] would drop the move
 * then; a screen the member already left drops it with its effect.
 */
@Composable
fun MoveWhenResumed(asked: Boolean, move: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(move)

    LaunchedEffect(asked, lifecycle) {
        if (asked) lifecycle.withResumed { latest() }
    }
}
