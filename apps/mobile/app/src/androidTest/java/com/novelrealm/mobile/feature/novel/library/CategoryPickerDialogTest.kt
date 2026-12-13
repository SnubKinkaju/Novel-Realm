package com.novelrealm.mobile.feature.novel.library

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CategoryPickerDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun theShelfChoiceIsDiscardedOnCancelAndCommittedOnlyOnConfirmation() {
        val shelf = ShelfRowResponse(count = 0, id = 8, name = "Favoris", position = 0)
        val summary = ShelfSummaryResponse(0, listOf(shelf), "1", 0, 0)
        val page = NovelLibraryUiState(3, summary = summary, picker = true)
        val visible = mutableStateOf(true)
        val sent = mutableListOf<NovelLibraryAction>()

        compose.setContent {
            NovelRealmTheme {
                if (visible.value) CategoryPickerDialog(page, sent::add) { visible.value = false }
            }
        }

        compose.onNodeWithText(shelf.name).performClick()
        compose.onNodeWithText(appString(R.string.common_cancel)).performClick()
        compose.runOnIdle { visible.value = true }
        compose.onNodeWithText(appString(R.string.novel_chapter_settings_ok_label)).performClick()
        compose.onNodeWithText(shelf.name).performClick()
        compose.onNodeWithText(appString(R.string.novel_chapter_settings_ok_label)).performClick()

        val expected = listOf(NovelLibraryAction.ApplyShelves(emptySet()), NovelLibraryAction.ApplyShelves(setOf(8L)))
        assertEquals(expected, sent)
    }

    private fun appString(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
