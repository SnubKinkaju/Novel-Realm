package com.novelrealm.mobile.feature.library.shelves

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.account.MemberListTab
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
        lateinit var navigation: NavHostController
        var saved: ShelfPreferenceResponse? = null
        val state = LibraryUiState(summary = ShelfSummaryResponse(0, emptyList(), "version", 0, 0))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            navigation = rememberNavController()
            NavHost(navigation, startDestination = LibraryTaskRoute.Manage) {
                composable<LibraryTaskRoute> {
                    val task = it.toRoute<LibraryTaskRoute>().task

                    if (task == LibraryTask.Destination) {
                        AddDestination(state, { navigation.popBackStack() }, { action ->
                            saved = (action as LibraryAction.ChooseDestination).preference
                        })
                    } else Text(task.name)
                }

                composable<MemberListsRoute> { Text(it.toRoute<MemberListsRoute>().tab.name) }
            }
        }

        compose.runOnIdle { navigation.navigate(LibraryTaskRoute(LibraryTask.Destination)) }
        compose.onNodeWithText("Toujours demander").assertIsDisplayed()
        compose.runOnIdle { navigation.navigate(MemberListsRoute(17, tab = MemberListTab.Following)) }
        compose.onNodeWithText("Following").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Following").assertIsDisplayed()
        compose.runOnIdle { navigation.popBackStack() }
        compose.onNodeWithText("Toujours demander").assertIsDisplayed()
        compose.onNodeWithText("Toujours demander").performClick()
        compose.onNodeWithText("Manage").assertIsDisplayed()
        assertEquals(ShelfPreferenceResponse(null, ShelfDestinationType.ASK), saved)
    }
}
