package com.novelrealm.mobile.core.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.test.espresso.Espresso
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.backstack.rememberRouteEntries
import com.novelrealm.mobile.core.ui.backstack.rememberRouteStack
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@Serializable
private data object ShelfRoute : NavKey

@Serializable
private data object BookRoute : NavKey

@Serializable
private data object PageRoute : NavKey

@Serializable
private data object ShelfListRoute : NavKey

@Serializable
private data object ShelfTaskRoute : NavKey

/** System back over the retained screens of a RetainedDisplay: the topmost transient thing first, then the screen. */
class RetainedLayersBackTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var stack: RouteStack
    private val gesture = DirectNavigationEventInput()

    private val still = SceneTransitions(push = { EnterTransition.None togetherWith ExitTransition.None },
        pop = { EnterTransition.None togetherWith ExitTransition.None })

    private fun showHost() {
        compose.setContent {
            val routes = rememberRouteStack(ShelfRoute)
            val provider = remember(routes) {
                entryProvider<NavKey> {
                    retainedScreen<ShelfRoute>(routes) { Shelf() }
                    retainedScreen<BookRoute>(routes) { Book() }
                    screen<PageRoute>(routes) { Text("page") }
                }
            }

            val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher

            DisposableEffect(dispatcher) {
                dispatcher.addInput(gesture)
                onDispose { dispatcher.removeInput(gesture) }
            }

            stack = routes
            RetainedDisplay(rememberRouteEntries(routes.places, routes.entries, provider), { routes.pop() }, still)
        }
    }

    /** A retained screen with a back stack of its own, as the shell and its tabs. */
    @Composable
    private fun Shelf() {
        val inner = rememberRouteStack(ShelfListRoute)
        val provider = remember(inner) {
            entryProvider<NavKey> {
                screen<ShelfListRoute>(inner) { Text("shelf", Modifier.clickable { inner.push(ShelfTaskRoute) }) }
                screen<ShelfTaskRoute>(inner) { Text("task") }
            }
        }

        StartedNavDisplay(rememberRouteEntries(inner.places, inner.entries, provider), { inner.pop() }, still)
    }

    /** A retained screen that opens a sheet and selects, as the library does. */
    @Composable
    private fun Book() {
        var sheet by remember { mutableStateOf(false) }
        var selecting by remember { mutableStateOf(false) }

        BackHandler(enabled = selecting) { selecting = false }
        Column {
            Text(if (selecting) "book selecting" else "book", Modifier.clickable { selecting = true })
            Text("options", Modifier.clickable { sheet = true })
        }

        if (sheet) AdaptiveSheet(onDismissRequest = { sheet = false }) { Text("sheet") }
    }

    private fun open(route: NavKey) = compose.runOnIdle { stack.push(route) }

    @Test
    fun backClosesASheetOpenedByARetainedScreenAndLeavesTheScreen() {
        showHost()
        open(BookRoute)
        compose.onNodeWithText("options").performClick()
        compose.onNodeWithText("sheet").assertIsDisplayed()

        Espresso.pressBack()

        compose.onNodeWithText("sheet").assertDoesNotExist()
        compose.onNodeWithText("book").assertIsDisplayed()
        compose.runOnIdle { assertEquals(BookRoute, stack.top) }
    }

    @Test
    fun backClearsTheSelectionOfARetainedScreenAndLeavesTheScreen() {
        showHost()
        open(BookRoute)
        compose.onNodeWithText("book").performClick()
        compose.onNodeWithText("book selecting").assertIsDisplayed()

        Espresso.pressBack()

        compose.onNodeWithText("book").assertIsDisplayed()
        compose.runOnIdle { assertEquals(BookRoute, stack.top) }
    }

    @Test
    fun backWithNothingOpenPopsTheRetainedScreen() {
        showHost()
        open(BookRoute)
        compose.onNodeWithText("book").assertIsDisplayed()

        Espresso.pressBack()

        compose.onNodeWithText("shelf").assertIsDisplayed()
        compose.runOnIdle { assertEquals(ShelfRoute, stack.top) }
    }

    @Test
    fun aCoveredScreenLeavesBackToTheScreenShownThoughItsOwnStackCouldPop() {
        showHost()
        compose.onNodeWithText("shelf").performClick()
        compose.onNodeWithText("task").assertIsDisplayed()
        open(PageRoute)
        compose.onNodeWithText("page").assertIsDisplayed()

        Espresso.pressBack()

        compose.onNodeWithText("task").assertIsDisplayed()
        compose.runOnIdle { assertEquals(ShelfRoute, stack.top) }

        Espresso.pressBack()

        compose.onNodeWithText("shelf").assertIsDisplayed()
    }

    @Test
    fun aPredictiveBackGestureKeepsTheRetainedScreenUntilItCompletes() {
        showHost()
        open(BookRoute)
        compose.onNodeWithText("book").assertIsDisplayed()

        compose.runOnIdle {
            gesture.backStarted(NavigationEvent(NavigationEvent.EDGE_LEFT))
            gesture.backProgressed(NavigationEvent(NavigationEvent.EDGE_LEFT, progress = 0.5f))
            gesture.backCancelled()
        }

        compose.onNodeWithText("book").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(BookRoute, stack.top)
            gesture.backStarted(NavigationEvent(NavigationEvent.EDGE_LEFT))
            gesture.backProgressed(NavigationEvent(NavigationEvent.EDGE_LEFT, progress = 0.5f))
            gesture.backCompleted()
        }

        compose.onNodeWithText("shelf").assertIsDisplayed()
        compose.runOnIdle { assertEquals(ShelfRoute, stack.top) }
    }
}
