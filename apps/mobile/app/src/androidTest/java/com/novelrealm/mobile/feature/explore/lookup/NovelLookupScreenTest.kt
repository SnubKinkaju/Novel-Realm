package com.novelrealm.mobile.feature.explore.lookup

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.network.ApiResult
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NovelLookupScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun retriesOnlyTheFailedPageAndKeepsTheLoadedBookClickable() {
        val book = NovelResponse("Mira", null, "", "", 7L, NovelStatus.ONGOING, "Rivages")
        val error = ApiResult.Error(null, "Offline")
        val page = mutableStateOf(NovelLookupUiState(isLoading = false))
        val actions = mutableListOf<NovelLookupAction>()
        val opened = mutableListOf<Long>()
        var backs = 0
        compose.setContent {
            NovelRealmTheme {
                LookupResults("Fantasy", page.value, NovelLookupNavigation({ backs++ }, opened::add), actions::add)
            }
        }

        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_no_results_empty)).assertIsDisplayed()
        compose.runOnIdle { page.value = NovelLookupUiState(isLoading = false, error = error) }
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.explore_connection_unavailable_message)).assertIsDisplayed()
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_retry)).performClick()
        assertEquals(listOf(NovelLookupAction.Retry), actions)

        compose.runOnIdle {
            page.value = NovelLookupUiState(novels = listOf(book), isLoading = false, pageError = error)
        }

        val row = hasText(book.title) and hasText(book.author) and hasClickAction()
        compose.onAllNodes(row).assertCountEquals(1)
        compose.onNode(row).performClick()
        assertEquals(listOf(book.id), opened)
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_retry)).performClick()
        assertEquals(listOf(NovelLookupAction.Retry, NovelLookupAction.LoadMore), actions)

        compose.runOnIdle {
            val books = listOf(book, book.copy(id = 8, title = "Brumes"))
            page.value = NovelLookupUiState(books, isLoading = false, endReached = true)
        }

        compose.onNode(row).assertIsDisplayed()
        compose.onNodeWithText("Brumes").assertIsDisplayed()
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_retry)).assertDoesNotExist()
        compose.onNodeWithText("Fantasy").assertIsDisplayed()
        compose.onNodeWithContentDescription(appString(com.novelrealm.mobile.R.string.common_back)).performClick()
        assertEquals(1, backs)
    }
}

private fun appString(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
