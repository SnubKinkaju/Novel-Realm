package com.novelrealm.mobile.feature.history.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val NOVEL = "Les Marées d’Ardent et le dernier veilleur du port"
private const val NOVEL_ID = 8L

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val state = HistoryUiState(isLoading = false,
        entries = listOf(chapter(2, LocalDate.now())), endReached = true)

    @Test
    fun chaptersAndCoversOpenSeparateDestinationsAtLargeType() {
        val actions = mutableListOf<HistoryAction>()
        show(state, actions::add, 2f)

        compose.onNodeWithText(NOVEL).performClick()
        compose.onNodeWithContentDescription(appString(com.novelrealm.mobile.R.string.history_cover_description, NOVEL))
            .performClick()

        assertEquals(listOf(HistoryAction.OpenReader(NOVEL_ID, 2), HistoryAction.OpenNovel(NOVEL_ID)), actions)
    }

    @Test
    fun theHeartAndTrashAddressDifferentObjects() {
        val actions = mutableListOf<HistoryAction>()
        show(state.copy(libraryIds = emptySet()), actions::add)

        compose.onNodeWithContentDescription(appString(com.novelrealm.mobile.R.string.history_add_to_library_description))
            .performClick()
        compose.onNodeWithContentDescription(appString(com.novelrealm.mobile.R.string.common_delete)).performClick()

        val hidden = HistoryAction.Hide(2, state.entries.first { it.chapterId == 2L }.readAt)
        assertEquals(listOf(HistoryAction.AddToLibrary(NOVEL_ID), hidden), actions)
    }

    @Test
    fun deletingTheWholeNovelRequiresAnExplicitChoice() {
        val actions = mutableListOf<HistoryAction>()
        show(state.copy(deletion = HistoryDeletion.Entry(2)), actions::add)

        compose.onNode(hasText(appString(com.novelrealm.mobile.R.string.common_delete)) and hasClickAction())
            .performClick()

        assertEquals(listOf(HistoryAction.ConfirmClear(true)), actions)
    }

    @Test
    fun emptyHistoryOffersExploreAndUnmatchedSearchDoesNot() {
        val actions = mutableListOf<HistoryAction>()
        show(state.copy(entries = emptyList()), actions::add)

        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.history_empty)).assertIsDisplayed()
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_explore_title)).performClick()
        assertEquals(listOf(HistoryAction.OpenExplore), actions)
        compose.onNodeWithContentDescription(appString(com.novelrealm.mobile.R.string.common_search)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("introuvable")
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_no_results_empty)).assertIsDisplayed()
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_explore_title)).assertDoesNotExist()
    }

    @Test
    fun globalErasureRequiresConfirmationAndCanBeCancelled() {
        val actions = mutableListOf<HistoryAction>()
        show(state.copy(deletion = HistoryDeletion.All), actions::add)

        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.history_clear_all_title)).assertIsDisplayed()
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_cancel)).performClick()

        assertEquals(listOf(HistoryAction.CancelClear), actions)
    }

    @Test
    fun aFailedDeletionDisplaysItsErrorInTheDialog() {
        val actions = mutableListOf<HistoryAction>()
        show(state.copy(deletion = HistoryDeletion.Entry(2), error = UiText.Raw("Service unavailable.")), actions::add)

        compose.onNodeWithText("Service unavailable.").assertIsDisplayed()
        compose.onNode(hasText(appString(com.novelrealm.mobile.R.string.common_delete)) and hasClickAction())
            .performClick()

        assertEquals(listOf(HistoryAction.ConfirmClear(true)), actions)
    }

    @Test
    fun aFailedLoadOffersRetryAndCachedReadingRemainsAvailableOffline() {
        val current = mutableStateOf(HistoryUiState())
        val actions = mutableListOf<HistoryAction>()
        compose.setContent { NovelRealmTheme { HostedHistory(current.value, actions::add) } }

        compose.onNodeWithContentDescription(appString(com.novelrealm.mobile.R.string.kit_loading_state)).assertIsDisplayed()
        compose.runOnIdle { current.value = HistoryUiState(isLoading = false,
            error = UiText.Raw("Service unavailable.")) }
        compose.onNodeWithText("Service unavailable.").assertIsDisplayed()
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_retry)).performClick()
        compose.runOnIdle { current.value = state.copy(isOffline = true) }
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_offline_title)).assertIsDisplayed()
        compose.onNodeWithText(NOVEL).performClick()

        assertEquals(listOf(HistoryAction.Refresh, HistoryAction.OpenReader(NOVEL_ID, 2)), actions)
    }

    private fun show(state: HistoryUiState, dispatch: (HistoryAction) -> Unit = {}, scale: Float = 1f) {
        compose.setContent {
            val density = Density(LocalDensity.current.density, scale)
            CompositionLocalProvider(LocalDensity provides density) {
                NovelRealmTheme(motion = NrMotion.Instant) { HostedHistory(state, dispatch) }
            }
        }
    }

    /** The history under the bar it hands to the screen that holds it. */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun HostedHistory(state: HistoryUiState, dispatch: (HistoryAction) -> Unit) {
        var bar by remember { mutableStateOf(NrPageBar()) }

        Column {
            val mode = bar.mode

            if (mode != null) mode() else AppBar(appString(com.novelrealm.mobile.R.string.common_recents_title),
                options = AppBarOptions(actions = bar.actions))
            HistoryContent(state, dispatch, chrome = HistoryChrome(onBar = { bar = it }))
        }
    }

    private fun chapter(number: Int, day: LocalDate) = HistoryEntryResponse(
        chapterId = number.toLong(), chapterNumber = number, chapterTitle = "La vigie", novelId = NOVEL_ID,
        novelTitle = NOVEL, novelCoverImageUrl = null, read = false, scrollPosition = 37,
        readAt = day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toString(),
    )

    private fun appString(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun appString(id: Int, vararg args: Any) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)
}
