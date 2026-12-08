package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.metadata
import com.novelrealm.mobile.core.ui.backstack.RouteStack

/**
 * The screens of a back stack that stay composed while another screen covers them. NavDisplay disposes a covered
 * entry, so going back to it composed, measured and drew the whole screen again in one frame, 80 to 120 ms for the
 * shell or a novel page, before the back animation could start. A retained screen is composed by [RetainedDisplay],
 * beside the NavDisplay, and the NavDisplay only draws its picture, so the transitions keep their look and their
 * lifecycles.
 */
@Stable
class RetainedScreens internal constructor() {
    private val layers = mutableStateMapOf<Any, GraphicsLayer>()
    private val windowLifecycles = mutableStateMapOf<Any, LifecycleOwner>()
    private val windows = mutableMapOf<Any, NavEntry<NavKey>>()

    /** The entries whose picture the NavDisplay draws now, in a transition or on screen. */
    internal val drawn: Set<Any> get() = windowLifecycles.keys

    /** The lifecycle the NavDisplay gives the picture of the entry of [contentKey], while it draws it. */
    internal fun windowOf(contentKey: Any): LifecycleOwner? = windowLifecycles[contentKey]

    /** What the NavDisplay shows of [entry]: its picture when it is retained, the entry itself otherwise. */
    internal fun windowOf(entry: NavEntry<NavKey>): NavEntry<NavKey> = if (!entry.isRetained) entry else {
        windows.getOrPut(entry.contentKey) { NavEntry(navEntry = entry) { RetainedWindow(this, entry.contentKey) } }
    }

    internal fun layerOf(contentKey: Any): GraphicsLayer? = layers[contentKey]

    internal fun attach(contentKey: Any, layer: GraphicsLayer) {
        layers[contentKey] = layer
    }

    internal fun detach(contentKey: Any) {
        layers.remove(contentKey)
    }

    internal fun attachWindow(contentKey: Any, lifecycle: LifecycleOwner) {
        windowLifecycles[contentKey] = lifecycle
    }

    internal fun detachWindow(contentKey: Any, lifecycle: LifecycleOwner) {
        if (windowLifecycles[contentKey] === lifecycle) windowLifecycles.remove(contentKey)
    }

    /** Forgets the pictures of the entries that left the back stack and that the NavDisplay no longer draws. */
    internal fun keepWindows(contentKeys: Set<Any>) {
        windows.keys.retainAll(contentKeys)
    }
}

/** The key of an entry's metadata that marks a retained screen. */
object RetainedKey : NavMetadataKey<Boolean>

internal val NavEntry<*>.isRetained: Boolean get() = RetainedKey in metadata

/** A screen of [stack] that stays composed under the screens opened over it; [RetainedDisplay] composes it. */
inline fun <reified T : NavKey> EntryProviderScope<NavKey>.retainedScreen(
    stack: RouteStack,
    noinline content: @Composable (EntryNavigator) -> Unit,
) = entry<T>(metadata = { route -> routeMetadata(route) + metadata { put(RetainedKey, true) } }) { route ->
    Navigated(stack, route, content)
}

/**
 * What the NavDisplay shows of a retained screen: its picture, which the display's transitions fade and slide, and the
 * lifecycle the display gives it, which the screen follows.
 */
@Composable
private fun RetainedWindow(retained: RetainedScreens, contentKey: Any) {
    val lifecycle = LocalLifecycleOwner.current

    DisposableEffect(contentKey, lifecycle) {
        retained.attachWindow(contentKey, lifecycle)
        onDispose { retained.detachWindow(contentKey, lifecycle) }
    }

    Box(Modifier.fillMaxSize().drawBehind { retained.layerOf(contentKey)?.let { drawLayer(it) } })
}
