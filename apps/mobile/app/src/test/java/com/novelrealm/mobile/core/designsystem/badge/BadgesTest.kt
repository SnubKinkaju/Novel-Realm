package com.novelrealm.mobile.core.designsystem.badge

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
class BadgesTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun theBadgeOfAnIconReadsNoReplacementCharacter() {
        compose.setContent { NovelRealmTheme { BadgeGroup { Badge(Icons.Outlined.Favorite) } } }

        assertEquals(0, compose.onAllNodesWithText("�", substring = true).fetchSemanticsNodes().size)
    }
}
