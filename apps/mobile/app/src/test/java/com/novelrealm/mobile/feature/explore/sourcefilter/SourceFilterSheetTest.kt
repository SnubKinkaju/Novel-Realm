package com.novelrealm.mobile.feature.explore.sourcefilter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sheet of the filters shows what the member picks at once, as the browse builds a new list on each change. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class SourceFilterSheetTest {
    @get:Rule val screen = ScreenshotRule()

    private val translated = Filter.CheckBox("Translated only")
    private val writer = Filter.Text("Writer")

    private fun show() {
        screen.show {
            var filters by remember { mutableStateOf(FilterList(translated, writer)) }

            SourceFilterSheet(filters, SourceFilterEvents({}, {}, {}) { filters = FilterList(it.list) })
        }
    }

    @Test
    fun aTickedBoxShowsTickedAtOnce() {
        show()

        screen.compose.onNodeWithText("Translated only").performClick()

        screen.compose.onNodeWithText("Translated only").assertIsOn()
        assertTrue(translated.state)
    }

    @Test
    fun theTextTypedInAFilterStaysInItsField() {
        show()

        screen.compose.onNode(hasSetTextAction()).performTextInput("Er Gen")

        screen.compose.onNode(hasSetTextAction()).assert(hasText("Er Gen"))
        assertEquals("Er Gen", writer.state)
    }
}
