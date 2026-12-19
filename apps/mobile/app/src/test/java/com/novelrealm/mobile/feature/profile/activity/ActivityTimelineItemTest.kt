package com.novelrealm.mobile.feature.profile.activity

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.core.ui.activity.SpoilerStatus
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class ActivityTimelineItemTest {
    @get:Rule val screen = ScreenshotRule()
    private val compose get() = screen.compose
    private val marked = socialPost(7, text = "The ending").copy(spoiler = true)
    private val current = mutableStateOf(marked)
    private var requests = 0

    @Test
    fun anOpenPostWithAMarkWaitsForOneLocalTapAndOnlyOpensThatPost() {
        show()
        compose.onNodeWithText("The ending").assertDoesNotExist()

        reveal()

        compose.onNodeWithText("The ending").assertIsDisplayed()
        assertEquals(0, requests)
        current.value = marked.copy(id = 8)
        compose.onNodeWithText("The ending").assertDoesNotExist()
    }

    @Test
    fun oneTapAlsoLiftsTheMarkOnceTheServerReturnsTheWords() {
        current.value = marked.copy(spoilerHidden = true, content = null)
        show()

        reveal()

        assertEquals(1, requests)
        compose.onNodeWithText("The ending").assertDoesNotExist()
        current.value = marked
        compose.onNodeWithText("The ending").assertIsDisplayed()
    }

    @Test
    fun theAuthorAndUnmarkedPostsKeepTheirWordsVisible() {
        current.value = marked.copy(mine = true)
        show()
        compose.onNodeWithText("The ending").assertIsDisplayed()

        current.value = socialPost(9, text = "Ordinary words")
        compose.onNodeWithText("Ordinary words").assertIsDisplayed()
    }

    private fun show() {
        val place = TimelinePlace(RailSpan(above = false, below = false), SpoilerStatus())

        screen.show { ActivityTimelineItem(current.value, place, TimelineEvents({}, {}, { requests++ })) }
    }

    private fun reveal() {
        compose.onNodeWithText(compose.activity.getString(R.string.kit_spoiler_reveal_label)).performClick()
    }
}
