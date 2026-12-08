package com.novelrealm.mobile.core.designsystem.appbar

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SearchToolbarOptionsTest {
    @get:Rule
    val compose = createComposeRule()

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun submittingClearingAndLeavingSearchHaveDistinctEffects() {
        val submitted = mutableListOf<String>()
        compose.setContent {
            var query by remember { mutableStateOf<String?>(null) }
            NovelRealmTheme {
                val options = SearchToolbarOptions(titleContent = { AppBarTitle("Bibliothèque") },
                    onSearch = { submitted += it })
                SearchToolbar(query, { query = it }, options = options)
            }
        }

        compose.onNodeWithContentDescription("Rechercher").performClick()
        compose.onNodeWithContentDescription("Rechercher").performTextInput("roman")
        compose.onNodeWithContentDescription("Rechercher").performImeAction()
        compose.onNodeWithContentDescription("Effacer").performClick()
        compose.onNodeWithContentDescription("Rechercher").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.onNodeWithText("Bibliothèque").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("roman"), submitted) }
    }
}
