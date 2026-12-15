package com.novelrealm.mobile.feature.novel.source

import android.content.Intent
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val CHAPTERS = 60

/** The chapters of a novel read on its site, which may count thousands of rows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class SourceNovelBodyTest {
    @get:Rule val screen = ScreenshotRule()

    @Test
    fun thePageFollowsTheChangesOfTheDayOnceForAllItsRows() {
        val published = Instant.parse("2024-10-02T09:00:00Z").toEpochMilli()
        val chapters = (CHAPTERS downTo 1).map { SChapter("/novels/brumes/$it", "Chapitre $it", it.toFloat(),
            dateUpload = published) }
        val state = SourceNovelUiState(SNovel("/novels/brumes", "La Mer des brumes"), detailsLoading = false,
            chapters = chapters, chaptersLoading = false)

        screen.show { SourceNovelContent(state, SourceNovelNavigation({}, {}, {}, { _, _ -> }, {}), {}) }
        screen.compose.onNode(hasScrollToIndexAction()).performScrollToIndex(CHAPTERS / 2)
        screen.compose.onNodeWithText("Chapitre ${CHAPTERS / 2 + 4}").assertExists()

        val receivers = shadowOf(RuntimeEnvironment.getApplication()).registeredReceivers
            .count { it.intentFilter.hasAction(Intent.ACTION_DATE_CHANGED) }

        assertEquals(1, receivers)
    }
}
