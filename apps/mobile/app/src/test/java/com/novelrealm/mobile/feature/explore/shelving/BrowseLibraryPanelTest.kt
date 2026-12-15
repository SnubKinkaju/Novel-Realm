package com.novelrealm.mobile.feature.explore.shelving

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import com.novelrealm.mobile.core.data.sheetreport.KnownNovel
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val pages = (1..4).map { SourcePage(1, "/novels/$it") }

/** The place of each cover of a browse in the library, read by the cover itself. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class BrowseLibraryPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun anAnswerOfTheServerRedrawsOnlyTheCoversItChanged() {
        val state = mutableStateOf(BrowseLibraryUiState())
        val membership = BrowseMembership(state) {}
        val drawn = mutableMapOf<SourcePage, Int>()

        compose.setContent {
            pages.forEach { page ->
                key(page) { CoverProbe(membership, page) { drawn[page] = (drawn[page] ?: 0) + 1 } }
            }
        }

        compose.runOnIdle { state.value = BrowseLibraryUiState(known = mapOf(pages[1] to KnownNovel(7, 70))) }
        compose.runOnIdle { state.value = state.value.copy(ids = setOf(7L), busy = setOf(pages[2])) }
        compose.runOnIdle { state.value = state.value.copy(notices = listOf(NrNotice("saved", UiText.Raw("Ajoutée")))) }
        compose.waitForIdle()

        assertEquals(mapOf(pages[0] to 1, pages[1] to 3, pages[2] to 2, pages[3] to 1), drawn)
        assertEquals(CoverMembership(KnownNovel(7, 70), inLibrary = true), membership.cover(pages[1]))
    }
}

@Composable
private fun CoverProbe(membership: BrowseMembership, page: SourcePage, onDraw: () -> Unit) {
    val place by membership.rememberCover(page)

    SideEffect(onDraw)
    BasicText(place.toString())
}
