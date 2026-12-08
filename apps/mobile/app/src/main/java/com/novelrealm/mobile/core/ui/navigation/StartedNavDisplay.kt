package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.compose.NavigationBackHandler

/**
 * A NavDisplay of [entries] that pops through [onBack], predictive back included, only while its screen is started,
 * as the back handlers of activity-compose do. A retained screen kept composed under another one, the shell under a
 * novel, holds a NavDisplay whose handler was added after the root's, so it would otherwise take back from the screen
 * shown. Its screens keep the back dispatcher of their window: a sheet or a dialog they open hears back in its own.
 * An entry marked as a dialog opens in a dialog over the screens under it.
 */
@Composable
fun StartedNavDisplay(
    entries: List<NavEntry<NavKey>>,
    onBack: () -> Unit,
    transitions: SceneTransitions,
    modifier: Modifier = Modifier,
) {
    val strategies = remember { listOf(DialogSceneStrategy<NavKey>()) }
    val sceneState = rememberSceneState(entries, strategies, onBack = onBack)
    val backState = rememberNavigationEventState(sceneState)
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val started = lifecycle.isAtLeast(Lifecycle.State.STARTED)

    // As NavDisplay does: a scene that shows several entries pops all of them.
    NavigationBackHandler(backState, isBackEnabled = started && sceneState.currentScene.previousEntries.isNotEmpty()) {
        repeat(sceneState.entries.size - sceneState.currentScene.previousEntries.size) { onBack() }
    }

    NavDisplay(sceneState, backState, modifier, transitionSpec = transitions.push,
        popTransitionSpec = transitions.pop, predictivePopTransitionSpec = { transitions.pop(this) })
}
