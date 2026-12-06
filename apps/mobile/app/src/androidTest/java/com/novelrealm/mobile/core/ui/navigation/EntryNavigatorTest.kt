package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private const val SECOND_TAP_MILLIS = 60L

@Serializable
private data object Tabs

@Serializable
private data object Novel

class EntryNavigatorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aDoubleTapOnBackPopsOneScreenAndLeavesTheStartDestinationShown() {
        lateinit var controller: NavHostController
        compose.setContent {
            controller = rememberNavController()
            NavHost(controller, startDestination = Tabs) {
                screen<Tabs>(controller) { Text("Onglets") }
                screen<Novel>(controller) { nav -> TextButton(onClick = nav.back) { Text("Retour") } }
            }
        }

        compose.runOnIdle { controller.navigate(Novel) }
        compose.onNodeWithText("Retour").assertIsDisplayed()

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Retour").performClick()
        compose.mainClock.advanceTimeBy(SECOND_TAP_MILLIS)
        compose.onNodeWithText("Retour").performClick()
        compose.mainClock.autoAdvance = true

        compose.onNodeWithText("Onglets").assertIsDisplayed()
        compose.runOnIdle { assertEquals(true, controller.currentDestination?.hasRoute<Tabs>()) }
    }
}
