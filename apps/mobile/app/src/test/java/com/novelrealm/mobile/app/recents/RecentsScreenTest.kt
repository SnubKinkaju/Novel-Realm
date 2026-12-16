package com.novelrealm.mobile.app.recents

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.junit4.createComposeRule
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import kotlinx.coroutines.flow.count
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val BESIDE_DELAY_MILLIS = 1_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class RecentsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aScrollRequestReachesOnlyTheListShown() = runTest {
        var shown = RecentsTab.Updates.ordinal
        val requests = flow {
            emit(Unit)
            shown = RecentsTab.History.ordinal
            emit(Unit)
            emit(Unit)
        }

        val updates = requests.whileShown(RecentsTab.Updates) { shown }.count()
        shown = RecentsTab.Updates.ordinal

        val history = requests.whileShown(RecentsTab.History) { shown }.count()

        assertEquals(1 to 2, updates to history)
    }

    @Test
    fun theTabOpensOnItsShownPageAloneThenComposesTheOtherOne() {
        val composed = mutableStateListOf<RecentsTab>()

        compose.mainClock.autoAdvance = false
        compose.setContent {
            NovelRealmTheme { RecentsScreen(RecentsNavigation()) { tab, _ -> SideEffect { composed += tab } } }
        }

        compose.mainClock.advanceTimeByFrame()

        val first = composed.distinct()

        compose.mainClock.advanceTimeBy(BESIDE_DELAY_MILLIS)

        assertEquals(listOf(RecentsTab.Updates) to RecentsTab.entries, first to composed.distinct().sorted())
    }
}
