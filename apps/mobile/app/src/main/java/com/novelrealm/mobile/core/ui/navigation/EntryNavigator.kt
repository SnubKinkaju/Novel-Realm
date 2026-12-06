package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog

/**
 * The moves of one destination, which act only while its [entry] is resumed, as Now in Android's `dropUnlessResumed`:
 * during the transition that opens or closes the screen, the entry is only started, so a second tap on a back arrow,
 * or on a row, reaches nothing rather than the screen below. [back] never pops the start destination, as Mihon's
 * `Navigator.canPop`, so that nothing leaves an empty window.
 */
class EntryNavigator(private val controller: NavController, val entry: NavBackStackEntry) {

    val back: () -> Unit = { move { if (previousBackStackEntry != null) popBackStack() } }

    fun navigate(route: Any, options: NavOptionsBuilder.() -> Unit = {}) = move { navigate(route, options) }

    /** Any other change of the back stack, under the same condition. */
    fun move(change: NavController.() -> Unit) {
        if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) controller.change()
    }
}

/** A screen of the graph, whose content gets the [EntryNavigator] of its entry. */
inline fun <reified T : Any> NavGraphBuilder.screen(
    controller: NavController,
    noinline content: @Composable AnimatedContentScope.(EntryNavigator) -> Unit,
) = composable<T> { entry -> content(remember(controller, entry) { EntryNavigator(controller, entry) }) }

/** A dialog of the graph, whose content gets the [EntryNavigator] of its entry. */
inline fun <reified T : Any> NavGraphBuilder.dialogScreen(
    controller: NavController,
    noinline content: @Composable (EntryNavigator) -> Unit,
) = dialog<T> { entry -> content(remember(controller, entry) { EntryNavigator(controller, entry) }) }
