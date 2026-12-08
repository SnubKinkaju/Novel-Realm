package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.backstack.rememberRouteEntries
import com.novelrealm.mobile.core.ui.backstack.rememberRouteStack
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@Serializable
private data object HomeRoute : NavKey

@Serializable
private data object CoverRoute : NavKey

class RetainedLayersTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var stack: RouteStack
    private var compositions = 0
    private var measures = 0
    private val measured = mutableIntStateOf(0)

    private fun showHost() {
        compose.setContent {
            val routes = rememberRouteStack(HomeRoute)
            val provider = remember(routes) {
                entryProvider<NavKey> {
                    retainedScreen<HomeRoute>(routes) { Home() }
                    screen<CoverRoute>(routes) { Text("cover") }
                }
            }

            val fade = SceneTransitions(push = { fadeIn() togetherWith fadeOut() },
                pop = { fadeIn() togetherWith fadeOut() })

            stack = routes
            RetainedDisplay(rememberRouteEntries(routes.places, routes.entries, provider), { routes.pop() }, fade)
        }
    }

    @Composable
    private fun Home() {
        var taps by rememberSaveable { mutableIntStateOf(0) }

        remember { compositions++ }

        Text("home $taps", Modifier.clickable { taps++ }.layout { measurable, constraints ->
            measured.intValue
            measures++

            val placeable = measurable.measure(constraints)

            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        })
    }

    private fun open(route: NavKey) = compose.runOnIdle { stack.push(route) }

    @Test
    fun aCoveredScreenComesBackWithItsStateWithoutBeingComposedAgain() {
        showHost()
        compose.onNodeWithText("home 0").performClick()

        open(CoverRoute)
        compose.onNodeWithText("cover").assertIsDisplayed()
        compose.runOnIdle { stack.pop() }

        compose.onNodeWithText("home 1").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, compositions) }
    }

    @Test
    fun aCoveredScreenIsNeitherShownNorMeasuredAgain() {
        showHost()

        open(CoverRoute)
        compose.onNodeWithText("cover").assertIsDisplayed()
        compose.onNodeWithText("home 0").assertIsNotDisplayed()

        val before = compose.runOnIdle { measures }

        compose.runOnIdle { measured.intValue++ }

        compose.runOnIdle { assertEquals(before, measures) }
    }
}
