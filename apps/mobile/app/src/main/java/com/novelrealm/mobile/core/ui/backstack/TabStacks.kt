package com.novelrealm.mobile.core.ui.backstack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.serialization.NavKeySerializer
import androidx.savedstate.SavedState
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** The screens of the tabs left aside, by the name of their first screen. */
private val AsideSerializer = MapSerializer(String.serializer(), ListSerializer(NavKeySerializer<NavKey>()))

/**
 * The back stacks of the tabs whose first screens are [roots], as Navigation 2 kept them: the first tab stays at the
 * bottom of the [shown] stack, the current tab is stacked over it, and a tab left for another keeps its screens aside
 * until it is chosen again. Going back from a tab to the first one forgets it, and leaving the first tab for another
 * forgets the screens pushed over it.
 */
@Stable
class TabStacks internal constructor(
    private val roots: List<NavKey>,
    val shown: RouteStack,
    aside: Map<String, List<NavKey>> = emptyMap(),
) {
    internal var aside by mutableStateOf(aside)
        private set

    /** The root of the current tab: a screen pushed over the first tab belongs to it. */
    val current: NavKey get() = shown.routes.getOrNull(1)?.takeIf { it in roots } ?: roots.first()

    /** The routes whose entries keep their state: those shown, then those of the tabs kept aside, at their places. */
    val kept: List<StackPlace>
        get() = shown.places + aside.values.flatMap { stack -> stack.mapIndexed { index, route ->
            StackPlace(index + 1, route)
        } }

    /** Shows the tab of [root], with the screens it was left on; the tab left keeps its own aside. */
    fun select(root: NavKey) {
        val left = current
        val above = shown.routes.drop(1)
        val kept = if (left == roots.first()) aside else aside + (left.toString() to above)
        val restored = if (root == roots.first()) emptyList() else kept[root.toString()] ?: listOf(root)

        aside = kept - root.toString()
        shown.popTo(roots.first()::class)
        restored.forEach(shown::push)
    }
}

/** The tabs of a screen, whose first screens are [roots], the first one at the bottom; saved with the screen. */
@Composable
fun rememberTabStacks(roots: List<NavKey>): TabStacks {
    val shown = rememberRouteStack(roots.first())
    val saver = Saver<TabStacks, SavedState>(
        save = { tabs -> encodeToSavedState(AsideSerializer, tabs.aside) },
        restore = { saved -> TabStacks(roots, shown, decodeFromSavedState(AsideSerializer, saved)) },
    )

    return rememberSaveable(roots, shown, saver = saver) { TabStacks(roots, shown) }
}
