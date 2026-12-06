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
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NovelLookupScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun retriesOnlyTheFailedPageAndKeepsTheLoadedBookClickable() {
        val book = NovelResponse("Mira", null, "", "", 7L, NovelStatus.ONGOING, "Rivages")
        val error = ApiResult.Error(null, "Offline")
        val page = mutableStateOf(ExploreUiState())
        val actions = mutableListOf<ExploreAction>()
        val opened = mutableListOf<Long>()
        var backs = 0
        compose.setContent {
            NovelRealmTheme {
                LookupResults("Fantasy", page.value, NovelLookupNavigation({ backs++ }, opened::add), actions::add)
            }
        }

        compose.onNodeWithText("Aucun roman").assertIsDisplayed()
        compose.runOnIdle { page.value = ExploreUiState(error = error) }
        compose.onNodeWithText("Connexion indisponible").assertIsDisplayed()
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(listOf(ExploreAction.Retry), actions)

        compose.runOnIdle { page.value = ExploreUiState(novels = listOf(book), pageError = error) }

        val row = hasText(book.title) and hasText(book.author) and hasClickAction()
        compose.onAllNodes(row).assertCountEquals(1)
        compose.onNode(row).performClick()
        assertEquals(listOf(book.id), opened)
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(listOf(ExploreAction.Retry, ExploreAction.LoadMore), actions)

        compose.runOnIdle {
            page.value = ExploreUiState(novels = listOf(book, book.copy(id = 8, title = "Brumes")), endReached = true)
        }

        compose.onNode(row).assertIsDisplayed()
        compose.onNodeWithText("Brumes").assertIsDisplayed()
        compose.onNodeWithText("Réessayer").assertDoesNotExist()
        compose.onNodeWithText("Fantasy").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour").performClick()
        assertEquals(1, backs)
    }
}
