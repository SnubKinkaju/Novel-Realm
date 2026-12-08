package com.novelrealm.mobile.core.ui.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * The link between a tab of the shell and the shell's bottom bar, which hides while the tab holds a selection, as
 * Mihon's does: [onChanged] says whether something is selected, and [current] whether the tab is still the shell's
 * current one.
 */
data class TabSelection(val onChanged: (Boolean) -> Unit = {}, val current: () -> Boolean = { true })

/**
 * Tells [link] whether [selecting] holds, on the first composition and at each change, and that nothing is selected
 * once the tab leaves. [selecting] is read here rather than in a side effect: a read there is not observed, so a new
 * selection never reached the shell. A selection still active when its tab stops being the current one ends through
 * [onEnd]; a screen pushed inside the tab, or a rotation, keeps it.
 */
@Composable
fun TabSelectionEffect(link: TabSelection, selecting: () -> Boolean, onEnd: () -> Unit) {
    val active = selecting()
    val latest by rememberUpdatedState(link)
    val stillSelecting by rememberUpdatedState(selecting)
    val end by rememberUpdatedState(onEnd)

    DisposableEffect(active) {
        latest.onChanged(active)
        onDispose { latest.onChanged(false) }
    }

    DisposableEffect(Unit) {
        onDispose { if (stillSelecting() && !latest.current()) end() }
    }
}
