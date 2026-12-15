package com.novelrealm.mobile.feature.novel.chapters

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import androidx.compose.ui.unit.Density
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChapterRowAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aReadChapterExposesEveryActionOnTheSameFocusTargetAtDoubleFontSize() {
        val chapter = ChapterResponse(chapterNumber = 3, id = 12L, novelId = 1L, title = "La vigie",
            createdAt = "2026-01-01T00:00:00Z", editionId = 1L, address = null, publishedAt = null)
        val row = ChapterRowUiState(chapter, ChapterProgress(12L, read = true), bookmarked = true,
            selected = false)
        val sent = mutableListOf<NovelDetailAction>()

        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                NovelRealmTheme { ChapterRow(row, sent::add) }
            }
        }

        compose.onNodeWithText(appString(R.string.novel_chapter_read_state)).assertDoesNotExist()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)).assertDoesNotExist()

        val chapterNode = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,
            "${appString(R.string.novel_chapter_read_state)}, ${appString(R.string.novel_chapter_bookmarked_state)}"))
        chapterNode.assertHeightIsAtLeast(NrSize.touch)

        val semantics = chapterNode.fetchSemanticsNode().config
        val marks = semantics[SemanticsActions.CustomActions]
        assertEquals(listOf(appString(R.string.novel_chapter_mark_unread_label),
            appString(R.string.novel_chapter_remove_bookmark_label)), marks.map { it.label })

        compose.runOnIdle {
            assertTrue(marks.first().action())
            assertTrue(marks.last().action())
            assertTrue(requireNotNull(semantics[SemanticsActions.OnLongClick].action).invoke())
        }

        assertEquals(listOf(NovelDetailAction.MarkChapterRead(12L, false), NovelDetailAction.ToggleBookmark(12L),
            NovelDetailAction.ChangeSelection(ChapterSelectionChange.ExtendTo(12L))), sent)
    }

    private fun appString(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun oppositeRowActionsRemainRepeatableAfterAChapterChanges() {
        val chapter = ChapterResponse(chapterNumber = 4, id = 18L, novelId = 1L, title = "Le phare",
            createdAt = "2026-01-01T00:00:00Z", editionId = 1L, address = null, publishedAt = null)
        val sent = mutableListOf<NovelDetailAction>()

        compose.setContent {
            var read by remember { mutableStateOf(false) }
            var bookmark by remember { mutableStateOf(false) }
            val row = ChapterRowUiState(chapter, ChapterProgress(chapter.id, read = read), bookmark, selected = false)

            NovelRealmTheme {
                ChapterRow(row, onAction = {
                    sent.add(it)

                    if (it is NovelDetailAction.MarkChapterRead) read = it.read

                    if (it is NovelDetailAction.ToggleBookmark) bookmark = !bookmark
                })
            }
        }

        val node = compose.onNodeWithText(chapter.title)
        node.performTouchInput { swipeRight() }
        compose.waitForIdle()
        node.performTouchInput { swipeRight() }
        compose.waitForIdle()
        node.performTouchInput { swipeLeft() }
        compose.waitForIdle()
        node.performTouchInput { swipeLeft() }
        compose.waitForIdle()

        assertEquals(listOf(NovelDetailAction.MarkChapterRead(chapter.id, true),
            NovelDetailAction.MarkChapterRead(chapter.id, false), NovelDetailAction.ToggleBookmark(chapter.id),
            NovelDetailAction.ToggleBookmark(chapter.id)), sent)
    }
}
