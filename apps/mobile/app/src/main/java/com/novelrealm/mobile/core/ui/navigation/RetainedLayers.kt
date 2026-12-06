package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.savedstate.compose.LocalSavedStateRegistryOwner

/**
 * Composes the retained screens of [retained]'s NavHost, under it: place it after the NavHost, which builds the graph
 * this reads. A screen the host does not show is neither measured, placed nor drawn, and keeps only its composition.
 */
@Composable
fun RetainedLayers(retained: RetainedScreens, modifier: Modifier = Modifier) {
    val controller = retained.controller
    val observed by controller.currentBackStackEntryAsState()
    // The flow says only on the next frame what the controller knows now: the first frame would have no shell.
    val top = controller.currentBackStackEntry ?: observed
    val visible by controller.visibleEntries.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()
    val composed = remember { mutableSetOf<NavBackStackEntry>() }
    val near = listOfNotNull(controller.startEntry(), controller.previousBackStackEntry, top).distinct()
    val shown = shownEntries(top, visible)
    val kept = keptEntries(near, shown, composed) { retained.contentOf(it.destination) != null }

    SideEffect {
        composed.clear()
        composed.addAll(kept)
    }

    ForgetPopped(holder, kept, visible)

    Box(modifier.fillMaxSize()) {
        kept.forEach { entry ->
            key(entry.id) { RetainedLayer(retained, entry, entry in shown, holder) }
        }
    }
}

private fun NavController.startEntry(): NavBackStackEntry? =
    runCatching { getBackStackEntry(graph.startDestinationId) }.getOrNull()

@Composable
private fun RetainedLayer(retained: RetainedScreens, entry: NavBackStackEntry, shown: Boolean,
    holder: SaveableStateHolder) {
    val content = retained.contentOf(entry.destination) ?: return
    val layer = rememberGraphicsLayer()
    val navigator = remember(retained, entry) { EntryNavigator(retained.controller, entry) }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    DisposableEffect(entry, layer) {
        retained.attach(entry, layer)
        onDispose { retained.detach(entry) }
    }

    // A disposed screen took its focus, and the keyboard, with it; a hidden one gives them up.
    LaunchedEffect(shown) { if (!shown && focused) focus.clearFocus(force = true) }

    CompositionLocalProvider(LocalLifecycleOwner provides entry, LocalViewModelStoreOwner provides entry,
        LocalSavedStateRegistryOwner provides entry) {
        holder.SaveableStateProvider(entry.id) {
            val frame = Modifier.recordInto(layer, shown).graphicsLayer().onFocusChanged { focused = it.hasFocus }

            ShownOnly(shown, frame) { content(navigator) }
        }
    }
}

/**
 * The saved state of an entry that left the back stack goes with it, as the NavHost's own does. An entry is destroyed
 * once popped and its transition over, which changes the [visible] entries; the whole host goes on a rotation, which
 * keeps its state.
 */
@Composable
private fun ForgetPopped(holder: SaveableStateHolder, kept: List<NavBackStackEntry>, visible: List<NavBackStackEntry>) {
    val known = remember { mutableMapOf<String, NavBackStackEntry>() }

    SideEffect { kept.forEach { known[it.id] = it } }

    LaunchedEffect(visible) {
        val popped = known.values.filter { it.lifecycle.currentState == Lifecycle.State.DESTROYED }

        popped.forEach { entry ->
            holder.removeState(entry.id)
            known.remove(entry.id)
        }
    }
}

/**
 * Lays [content] out only while [shown]. A hidden screen places none of its children, which takes its whole tree out
 * of layout and drawing: a state it reads, such as the system bars the reader hides, then measures nothing of it. A
 * layout modifier that skipped its content would leave that content placed, and measured again at every frame of the
 * bars' animation.
 */
@Composable
private fun ShownOnly(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Layout(content, modifier) { measurables, constraints ->
        if (!shown) return@Layout layout(constraints.minWidth, constraints.minHeight) {}

        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val width = (placeables.maxOfOrNull { it.width } ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (placeables.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(width, height) { placeables.forEach { it.place(0, 0) } }
    }

/**
 * The screen draws into [layer] only, and only while [shown]; the NavHost's window draws that layer, through its own
 * transitions. The screen keeps a layer of its own under it, so that a frame which draws the window again only records
 * a reference to the screen, not the whole screen.
 */
private fun Modifier.recordInto(layer: GraphicsLayer, shown: Boolean): Modifier = drawWithContent {
    if (shown) layer.record { this@drawWithContent.drawContent() }
}
