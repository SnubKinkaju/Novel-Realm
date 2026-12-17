package com.novelrealm.mobile.core.ui.category

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class ChangeCategoryDialogTest {
    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun scrollingToTheLastCategoryKeepsTheFirstChoiceAndLeavesMixedRowsAlone() {
        val choices = (1L..20L).map { id ->
            val category = CategoryOption(id, "Shelf $id")

            when (id) {
                1L -> CheckboxChoice.State.Checked(category)
                20L -> CheckboxChoice.TriState.None(category)
                else -> CheckboxChoice.TriState.Exclude(category)
            }
        }

        val added = mutableListOf<Long>()
        val removed = mutableListOf<Long>()
        val actions = ChangeCategoryActions({}, {}) { include, exclude ->
            added += include
            removed += exclude
        }

        compose.setContent { NovelRealmTheme { ChangeCategoryDialog(choices, actions) } }
        compose.onNodeWithText("Shelf 1").performScrollTo().performClick().assertIsOff()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(choices.lastIndex)
        compose.onNodeWithText("Shelf 20").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithText(context.getString(R.string.ui_shelf_confirm_label))
            .assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertEquals(listOf(20L), added)
        assertEquals(listOf(1L), removed)
    }

    @Test
    fun anEmptyListClosesBeforeOpeningTheEditor() {
        val events = mutableListOf<String>()
        val actions = ChangeCategoryActions({ events += "close" }, { events += "edit" }) { _, _ -> events += "save" }

        compose.setContent { NovelRealmTheme { ChangeCategoryDialog(emptyList(), actions) } }
        compose.onNodeWithText(context.getString(R.string.ui_category_edit_label)).performClick()

        assertEquals(listOf("close", "edit"), events)
    }
}
