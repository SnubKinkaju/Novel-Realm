package com.novelrealm.mobile.core.ui.selection

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class ChapterSelectionBarTest {
    @get:Rule val compose = createComposeRule()

    private val saved = SelectedChapter(1L, true, false, started = false, downloaded = true, failed = false)
    private val missing = SelectedChapter(2L, false, false, started = false, downloaded = false, failed = false)

    @Test
    fun removingBookmarksIsOfferedOnlyWhenEveryChapterHasOne() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val changes = mutableListOf<Boolean>()
        val selection = mutableStateOf(ChapterSelection(listOf(saved, missing)))
        val commands = ChapterCommands({ changes.add(it) }, {}, null, {})

        compose.setContent { NovelRealmTheme { ChapterSelectionBar(selection.value, commands) } }
        compose.onNodeWithContentDescription(context.getString(R.string.novel_bookmark_chapter_label)).performClick()
        compose.runOnIdle { selection.value = ChapterSelection(listOf(saved, missing.copy(bookmark = true))) }
        compose.onNodeWithContentDescription(context.getString(R.string.novel_remove_bookmark_label)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(true, false), changes)
    }

    @Test
    fun cancelKeepsTheSelectionAndConfirmDeletesOnlyDownloadedChapters() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val delete = context.getString(R.string.common_delete)
        val deleted = mutableListOf<List<Long>>()
        val selection = ChapterSelection(listOf(saved, missing))
        val commands = ChapterCommands({}, {}, null, { deleted.add(it) })

        compose.setContent { NovelRealmTheme { ChapterSelectionBar(selection, commands) } }
        compose.onNodeWithContentDescription(delete).performClick()
        compose.onNodeWithText(context.getString(R.string.common_cancel)).performClick()

        assertEquals(emptyList<List<Long>>(), deleted)

        compose.onNodeWithContentDescription(delete).performClick()
        compose.onNodeWithText(delete).performClick()
        compose.waitForIdle()

        assertEquals(listOf(listOf(1L)), deleted)
    }

    @Test
    fun aNewDownloadCannotBeDeletedByAnOldConfirmation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val delete = context.getString(R.string.common_delete)
        val selection = mutableStateOf(ChapterSelection(listOf(saved, missing)))
        val commands = ChapterCommands({}, {}, null, {})

        compose.setContent { NovelRealmTheme { ChapterSelectionBar(selection.value, commands) } }
        compose.onNodeWithContentDescription(delete).performClick()
        compose.onNodeWithText(delete).assertExists()

        compose.runOnIdle { selection.value = ChapterSelection(listOf(saved, saved.copy(id = 2L))) }

        compose.onNodeWithText(delete).assertDoesNotExist()
    }
}
