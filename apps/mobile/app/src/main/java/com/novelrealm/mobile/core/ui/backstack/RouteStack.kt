package com.novelrealm.mobile.core.ui.backstack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.novelrealm.mobile.core.ui.opening.OpeningTrace
import kotlin.reflect.KClass

/**
 * A route at its place in a back stack. Its [contentKey] names the saved state and the ViewModels of its entry: the
 * same route opened twice, a novel reached again from a profile, keeps two entries apart by their depth.
 */
@Immutable
data class StackPlace(val depth: Int, val route: NavKey) {
    val contentKey: String get() = "$depth:$route"
}

/**
 * A back stack of routes, which Navigation 3 leaves to the app, saved with the screen. Its moves never pop the start
 * route, as Mihon's `Navigator.canPop`, so that nothing leaves an empty window. Each entry has a [SavedStateHandle] of
 * its own, [handleOf], for what a screen hands the entry under or over it, as Navigation 2's back stack entries had.
 */
@Stable
class RouteStack internal constructor(private val keys: MutableList<NavKey>, internal val entries: EntryHandles) {

    val routes: List<NavKey> get() = keys

    val top: NavKey get() = keys.last()

    val places: List<StackPlace> get() = keys.mapIndexed(::StackPlace)

    /** Opens [route] over the others; the tap that asks for a traced screen starts the section of its opening. */
    fun push(route: NavKey) {
        keys.add(route)
        OpeningTrace.begin(route)
    }

    /** Opens [routes] over the others at once, as a tab that comes back: only the one shown opens. */
    fun pushAll(routes: List<NavKey>) {
        keys.addAll(routes)
        routes.lastOrNull()?.let(OpeningTrace::begin)
    }

    /** Pops the top route, unless it is the start one; says whether it did. */
    fun pop(): Boolean {
        val popped = keys.size > 1

        if (popped) keys.removeAt(keys.lastIndex)

        return popped
    }

    /** Pops the routes above the last one of [route]'s class, and that one too when [inclusive]; without one, none. */
    fun popTo(route: KClass<out NavKey>, inclusive: Boolean = false) {
        val index = keys.indexOfLast { route.isInstance(it) }

        if (index < 0) return

        val kept = (if (inclusive) index else index + 1).coerceAtLeast(1)

        while (keys.size > kept) keys.removeAt(keys.lastIndex)
    }

    /**
     * Opens [route] unless it shows already, as Navigation 2's `launchSingleTop`: over a route of the same class, the
     * new one takes its place, so that a link to another post opens that post.
     */
    fun pushSingleTop(route: NavKey) {
        when {
            top == route -> Unit
            top::class == route::class && keys.size > 1 -> {
                keys[keys.lastIndex] = route
                OpeningTrace.begin(route)
            }

            else -> push(route)
        }
    }

    /** The saved state of the entry at [depth], which a screen fills before that entry shows, or after. */
    fun handleOf(depth: Int): SavedStateHandle = entries.handleOf(StackPlace(depth, keys[depth]).contentKey)

    /** The ViewModels of the entry at [depth] while it is composed, for a screen that shares them, such as reviews. */
    fun ownerOf(depth: Int): ViewModelStoreOwner? =
        keys.getOrNull(depth)?.let { entries.ownerOf(StackPlace(depth, it).contentKey) }
}

/** The back stack of a screen, which starts at [start] and is saved with it, its entries' handles included. */
@Composable
fun rememberRouteStack(start: NavKey): RouteStack {
    val keys: NavBackStack<NavKey> = rememberNavBackStack(start)
    val handles = rememberEntryHandles()

    return remember(keys, handles) { RouteStack(keys, handles) }
}
