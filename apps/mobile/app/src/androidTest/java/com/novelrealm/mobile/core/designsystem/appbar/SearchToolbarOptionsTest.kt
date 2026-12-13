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
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SearchToolbarOptionsTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun submittingClearingAndLeavingSearchHaveDistinctEffects() {
        val submitted = mutableListOf<String>()
        compose.setContent {
            var query by remember { mutableStateOf<String?>(null) }
            NovelRealmTheme {
                val options = SearchToolbarOptions(titleContent = { AppBarTitle(resources.getString(R.string.common_library_title)) },
                    onSearch = { submitted += it })
                SearchToolbar(query, { query = it }, options = options)
            }
        }

        compose.onNodeWithContentDescription(resources.getString(R.string.common_search)).performClick()
        compose.onNodeWithContentDescription(resources.getString(R.string.common_search)).performTextInput("roman")
        compose.onNodeWithContentDescription(resources.getString(R.string.common_search)).performImeAction()
        compose.onNodeWithContentDescription(resources.getString(R.string.kit_search_clear_description)).performClick()
        compose.onNodeWithContentDescription(resources.getString(R.string.common_search)).assertIsDisplayed()
        compose.onNodeWithContentDescription(resources.getString(R.string.common_back)).performClick()
        compose.onNodeWithText(resources.getString(R.string.common_library_title)).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("roman"), submitted) }
    }
}
