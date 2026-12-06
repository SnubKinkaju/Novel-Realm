package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlin.reflect.KClass

/**
 * The screens of a NavHost that stay composed while another screen covers them. Navigation Compose disposes a covered
 * entry, so going back to it composed, measured and drew the whole screen again in one frame, 80 to 120 ms for the
 * shell or a novel page, before the back animation could start. A retained screen is composed by [RetainedLayers],
 * beside the NavHost, and the NavHost only draws its picture, so the transitions keep their look and their lifecycles.
 */
@Stable
class RetainedScreens internal constructor(internal val controller: NavController) {
    private val contents = mutableStateMapOf<KClass<*>, @Composable (EntryNavigator) -> Unit>()
    private val layers = mutableStateMapOf<String, GraphicsLayer>()

    fun register(route: KClass<*>, content: @Composable (EntryNavigator) -> Unit) {
        contents[route] = content
    }

    internal fun contentOf(destination: NavDestination): (@Composable (EntryNavigator) -> Unit)? =
        contents.entries.firstOrNull { destination.isRoute(it.key) }?.value

    internal fun layerOf(entry: NavBackStackEntry): GraphicsLayer? = layers[entry.id]

    internal fun attach(entry: NavBackStackEntry, layer: GraphicsLayer) {
        layers[entry.id] = layer
    }

    internal fun detach(entry: NavBackStackEntry) {
        layers.remove(entry.id)
    }
}

@Composable
fun rememberRetainedScreens(controller: NavController): RetainedScreens = remember(controller) {
    RetainedScreens(controller)
}

/** A screen of the graph that stays composed under the screens opened over it; [RetainedLayers] composes it. */
inline fun <reified T : Any> NavGraphBuilder.retainedScreen(
    retained: RetainedScreens,
    noinline content: @Composable (EntryNavigator) -> Unit,
) {
    retained.register(T::class, content)
    composable<T> { entry -> RetainedWindow(retained, entry) }
}

/** What the NavHost shows of a retained screen: its picture, which the host's transitions fade and slide. */
@PublishedApi
@Composable
internal fun RetainedWindow(retained: RetainedScreens, entry: NavBackStackEntry) {
    Box(Modifier.fillMaxSize().drawBehind { retained.layerOf(entry)?.let { drawLayer(it) } })
}
