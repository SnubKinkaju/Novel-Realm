package com.novelrealm.mobile.core.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.backstack.rememberRouteEntries
import com.novelrealm.mobile.core.ui.backstack.rememberRouteStack
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private const val SECOND_TAP_MILLIS = 60L

@Serializable
private data object Tabs : NavKey

@Serializable
private data object Novel : NavKey

class EntryNavigatorTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule val compose = createComposeRule()

    @Test
    fun aDoubleTapOnBackPopsOneScreenAndLeavesTheStartDestinationShown() {
        lateinit var stack: RouteStack
        compose.setContent {
            val routes = rememberRouteStack(Tabs)
            val provider = remember(routes) {
                entryProvider<NavKey> {
                    screen<Tabs>(routes) { Text("Onglets") }
                    screen<Novel>(routes) { nav -> TextButton(onClick = nav.back) { Text(resources.getString(R.string.common_back)) } }
                }
            }

            stack = routes
            NavDisplay(rememberRouteEntries(routes.places, routes.entries, provider), onBack = { routes.pop() })
        }

        compose.runOnIdle { stack.push(Novel) }
        compose.onNodeWithText(resources.getString(R.string.common_back)).assertIsDisplayed()

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(resources.getString(R.string.common_back)).performClick()
        compose.mainClock.advanceTimeBy(SECOND_TAP_MILLIS)
        compose.onNodeWithText(resources.getString(R.string.common_back)).performClick()
        compose.mainClock.autoAdvance = true

        compose.onNodeWithText("Onglets").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(Tabs), stack.routes) }
    }
}
