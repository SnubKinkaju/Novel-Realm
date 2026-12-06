package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.zIndex
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@Serializable
private object HomeRoute

@Serializable
private object CoverRoute

class RetainedLayersTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var controller: NavHostController
    private var compositions = 0
    private var measures = 0
    private val measured = mutableIntStateOf(0)

    private fun showHost() {
        compose.setContent {
            val navController = rememberNavController()
            val retained = rememberRetainedScreens(navController)

            controller = navController

            Box {
                NavHost(navController, startDestination = HomeRoute) {
                    retainedScreen<HomeRoute>(retained) { Home() }
                    composable<CoverRoute> { Text("cover") }
                }

                RetainedLayers(retained, Modifier.zIndex(-1f))
            }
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

    private fun open(route: Any) = compose.runOnIdle { controller.navigate(route) }

    @Test
    fun aCoveredScreenComesBackWithItsStateWithoutBeingComposedAgain() {
        showHost()
        compose.onNodeWithText("home 0").performClick()

        open(CoverRoute)
        compose.onNodeWithText("cover").assertIsDisplayed()
        compose.runOnIdle { controller.popBackStack() }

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
