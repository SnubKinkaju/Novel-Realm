package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.DialogSceneStrategy
import com.novelrealm.mobile.core.ui.backstack.RouteArguments
import com.novelrealm.mobile.core.ui.backstack.RouteArgumentsKey
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.backstack.entryHandle
import kotlinx.serialization.serializer

/**
 * The moves of one entry of [stack], which act only while the entry is resumed, as Now in Android's
 * `dropUnlessResumed`: during the transition that opens or closes the screen, the entry is only started, so a second
 * tap on a back arrow, or on a row, reaches nothing rather than the screen below. [back] never pops the start route.
 */
class EntryNavigator(
    private val stack: RouteStack,
    val key: NavKey,
    private val lifecycle: Lifecycle,
    /** The saved state of the entry, which a screen under or over it may fill too. */
    val handle: SavedStateHandle = SavedStateHandle(),
) {

    val back: () -> Unit = { move { pop() } }

    /** Opens [route], a [NavKey], over this entry. */
    fun navigate(route: Any) = move { push(route.asRoute()) }

    /** Any other change of the back stack, under the same condition. */
    fun move(change: RouteStack.() -> Unit) {
        if (lifecycle.currentState == Lifecycle.State.RESUMED) stack.change()
    }

    /** The route of this entry, as the type its screen expects. */
    inline fun <reified T : NavKey> route(): T = checkNotNull(key as? T) { "The entry of $key is not a ${T::class}" }
}

/** [this] as a route of a back stack; a screen hands its navigation any target, and only routes are opened. */
fun Any.asRoute(): NavKey = this as? NavKey ?: error("$this is not a route")

/** A screen of [stack], whose content gets the [EntryNavigator] of its entry. */
inline fun <reified T : NavKey> EntryProviderScope<NavKey>.screen(
    stack: RouteStack,
    noinline content: @Composable (EntryNavigator) -> Unit,
) = entry<T>(metadata = { route -> routeMetadata(route) }) { route -> Navigated(stack, route, content) }

/** A dialog of [stack], over the screen under it, whose content gets the [EntryNavigator] of its entry. */
inline fun <reified T : NavKey> EntryProviderScope<NavKey>.dialogScreen(
    stack: RouteStack,
    noinline content: @Composable (EntryNavigator) -> Unit,
) = entry<T>(metadata = { route -> routeMetadata(route) + DialogSceneStrategy.dialog() }) { route ->
    Navigated(stack, route, content)
}

/** What every entry of a screen carries: the arguments its ViewModels start from. */
@PublishedApi
internal inline fun <reified T : NavKey> routeMetadata(route: T): Map<String, Any> =
    metadata { put(RouteArgumentsKey, RouteArguments(route, serializer<T>())) }

@PublishedApi
@Composable
internal fun Navigated(stack: RouteStack, route: NavKey, content: @Composable (EntryNavigator) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val handle = LocalViewModelStoreOwner.current.entryHandle ?: remember { SavedStateHandle() }

    content(remember(stack, route, lifecycle, handle) { EntryNavigator(stack, route, lifecycle, handle) })
}
