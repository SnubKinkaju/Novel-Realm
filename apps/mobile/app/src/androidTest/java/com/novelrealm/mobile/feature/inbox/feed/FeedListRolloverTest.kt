package com.novelrealm.mobile.feature.inbox.feed

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.ui.date.LocalDay
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test

class FeedListRolloverTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun anOpenFeedMovesTheSameItemsBetweenSectionsAtMidnightAndAfterAZoneChange() {
        val zone = ZoneOffset.ofHours(1)
        val midnight = Instant.parse("2026-04-01T23:00:00Z")
        val day = mutableStateOf(LocalDay.from(Clock.fixed(midnight.minusSeconds(1), zone)))
        val rows = listOf("2026-04-01T23:59:00+01:00", "invalid")
        val page = FeedPage(rows, false, null, false, false, false, null)
        val spec = FeedSpec<String>({ it }, { it }, "", {}, {})
        compose.setContent {
            NovelRealmTheme { FeedList(page, spec, day = day.value) { Text(it) } }
        }

        compose.onNodeWithText(text(R.string.inbox_feed_today_label)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.inbox_feed_earlier_label)).assertIsDisplayed()
        compose.runOnIdle { day.value = LocalDay.from(Clock.fixed(midnight, zone)) }
        compose.onNodeWithText(text(R.string.inbox_feed_week_label)).assertIsDisplayed()
        compose.runOnIdle { day.value = LocalDay.from(Clock.fixed(midnight, ZoneOffset.UTC)) }
        compose.onNodeWithText(text(R.string.inbox_feed_today_label)).assertIsDisplayed()
    }

    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
