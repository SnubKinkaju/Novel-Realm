package com.novelrealm.mobile.feature.settings.hub

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.ui.settings.PREFERENCE_TARGET
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsNavigation
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsScreen
import com.novelrealm.mobile.feature.reader.settings.readerSearchScreen
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page
import com.novelrealm.mobile.feature.settings.search.SettingsSearchNavigation
import com.novelrealm.mobile.feature.settings.search.SettingsSearchScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theSearchButtonOfTheBarOpensTheSearchAndARowItsCategory() {
        val opened = mutableListOf<Any>()
        compose.setContent {
            NovelRealmTheme {
                SettingsScreen(SettingsNavigation({}, { opened += it }, { opened += "search" }, {})) {}
            }
        }

        compose.onNodeWithContentDescription("Rechercher").performClick()
        compose.onNodeWithText("Sécurité et confidentialité").assertIsDisplayed().performClick()
        assertEquals(listOf("search", Page.Privacy), opened)
    }

    @Test
    fun aSettingFoundUnderItsBreadcrumbsOpensItsScreenOnIt() {
        compose.setContent {
            NovelRealmTheme {
                val nav = rememberNavController()
                NavHost(nav, startDestination = "search") {
                    composable("search") {
                        SettingsSearchScreen(SettingsSearchNavigation({}) { _, key ->
                            nav.navigate("reader")
                            nav.currentBackStackEntry?.savedStateHandle?.set(PREFERENCE_TARGET, key)
                        }) { page -> if (page == Page.Reader) readerSearchScreen() else emptyList() }
                    }

                    composable("reader") { ReaderSettingsScreen(ReaderSettingsNavigation { nav.popBackStack() }) }
                }
            }
        }

        compose.onNode(hasSetTextAction()).performTextInput("  MARGES laterales  ")
        compose.onNodeWithText("Lecteur > Affichage").assertIsDisplayed()
        compose.onNodeWithText("Marges latérales").performClick()
        compose.onNodeWithText("Marges latérales").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour").assertIsDisplayed()
    }
}
