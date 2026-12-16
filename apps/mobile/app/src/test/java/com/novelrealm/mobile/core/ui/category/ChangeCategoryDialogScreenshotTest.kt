package com.novelrealm.mobile.core.ui.category

import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val ACTIONS = ChangeCategoryActions(onDismissRequest = {}, onEditCategories = {}, onConfirm = { _, _ -> })

/** The categories of novels to move: one, checked or not, or several that differ, and none created yet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class ChangeCategoryDialogScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()

    @Test
    fun eachCategoryIsCheckedUncheckedOrLeftAsItIs() {
        val selection = listOf(
            CheckboxChoice.TriState.Include(CategoryOption(1, "À lire")),
            CheckboxChoice.TriState.Exclude(CategoryOption(2, "En cours")),
            CheckboxChoice.TriState.None(CategoryOption(3, "Favoris")),
        )

        screenshots.captureDialog("category-change") { ChangeCategoryDialog(selection, ACTIONS) }
    }

    @Test
    fun withoutCategoriesTheDialogInvitesToCreateOne() {
        screenshots.captureDialog("category-change-empty") { ChangeCategoryDialog(emptyList(), ACTIONS) }
    }
}
