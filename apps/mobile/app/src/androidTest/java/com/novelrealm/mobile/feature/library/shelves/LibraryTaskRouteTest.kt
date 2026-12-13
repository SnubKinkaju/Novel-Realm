package com.novelrealm.mobile.feature.library.shelves

import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.account.MemberListTab
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.backstack.rememberRouteEntries
import com.novelrealm.mobile.core.ui.backstack.rememberRouteStack
import com.novelrealm.mobile.feature.library.manage.AddDestination
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.member.lists.MemberListsRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibraryTaskRouteTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun memberDirectionAndLibraryTaskSurviveRestoringTheBackStack() {
        lateinit var navigation: RouteStack
        var saved: ShelfPreferenceResponse? = null
        val state = LibraryUiState(summary = ShelfSummaryResponse(0, emptyList(), "version", 0, 0))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val stack = rememberRouteStack(LibraryTaskRoute.Manage)
            val provider = remember(stack) {
                entryProvider<NavKey> {
                    entry<LibraryTaskRoute> { route ->
                        if (route.task == LibraryTask.Destination) {
                            AddDestination(state, { stack.pop() }, { action ->
                                saved = (action as LibraryAction.ChooseDestination).preference
                            })
                        } else Text(route.task.name)
                    }

                    entry<MemberListsRoute> { route -> Text(route.tab.name) }
                }
            }

            navigation = stack
            NavDisplay(rememberRouteEntries(stack.places, stack.entries, provider), onBack = { stack.pop() })
        }

        compose.runOnIdle { navigation.push(LibraryTaskRoute(LibraryTask.Destination)) }
        compose.onNode(isNotSelected() and hasClickAction()).assertIsDisplayed()
        compose.runOnIdle { navigation.push(MemberListsRoute(17, tab = MemberListTab.Following)) }
        compose.onNodeWithText("Following").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Following").assertIsDisplayed()
        compose.runOnIdle { navigation.pop() }
        compose.onNode(isNotSelected() and hasClickAction()).assertIsDisplayed()
        compose.onNode(isNotSelected() and hasClickAction()).performClick()
        compose.onNodeWithText("Manage").assertIsDisplayed()
        assertEquals(ShelfPreferenceResponse(null, ShelfDestinationType.ASK), saved)
    }
}
