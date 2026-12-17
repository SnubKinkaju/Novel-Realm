package com.novelrealm.mobile.feature.library.categoryedit

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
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
class CategoryDialogsCreateTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun theKeyboardAndButtonShareValidationAndSubmitOnlyOnce() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val saved = mutableListOf<String>()
        var dismissals = 0

        compose.setContent {
            NovelRealmTheme {
                CategoryCreateDialog({ dismissals++ }, listOf("Winter")) { saved += it }
            }
        }

        val input = compose.onNode(hasSetTextAction())
        val submit = compose.onNodeWithText(context.getString(R.string.library_shelf_add_label))

        submit.assertIsNotEnabled()
        input.performTextReplacement("Winter")
        submit.assertIsNotEnabled()
        input.performImeAction()

        assertEquals(emptyList<String>(), saved)

        input.performTextReplacement("Spring")
        submit.assertIsEnabled()
        input.performImeAction()
        submit.assertIsNotEnabled()
        input.performImeAction()

        assertEquals(listOf("Spring"), saved)
        assertEquals(1, dismissals)
    }
}
