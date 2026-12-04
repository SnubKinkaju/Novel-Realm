package com.novelrealm.mobile.ui.reader.chapter.screen

import com.novelrealm.mobile.ui.reader.chapter.overlay.ChapterSocialState
import com.novelrealm.mobile.ui.reader.chapter.page.NO_BLOCK
import com.novelrealm.mobile.ui.reader.comment.discussion.ChapterCommentsUiState
import com.novelrealm.mobile.ui.reader.passage.social.PassageSocialUiState
import com.novelrealm.mobile.ui.reader.quote.ChapterQuoteUiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLOCK = 4

class ReaderScreenStateTest {

    @Test
    fun aTapClosesTheGifPickerBeforeTheComposerThatOpenedIt() {
        val layers = ReaderLayers(commentGifPicker = true, commentComposer = true, settings = true)

        assertEquals(ReaderLayer.COMMENT_GIF_PICKER, layers.topmost)
        assertEquals(ReaderLayer.COMMENT_COMPOSER, layers.copy(commentGifPicker = false, settings = false).topmost)
    }

    @Test
    fun theSettingsCloseBeforeTheChapterPanels() {
        val layers = ReaderLayers(settings = true, quoteComposer = true, passageThread = true)

        assertEquals(ReaderLayer.SETTINGS, layers.topmost)
        assertEquals(ReaderLayer.QUOTE_COMPOSER, layers.copy(settings = false).topmost)
        assertNull(ReaderLayers().topmost)
    }

    @Test
    fun onlyAPanelCoversThePageNotAGifPickerAlone() {
        assertFalse(ReaderLayers(commentGifPicker = true, passageGifPicker = true).coversPage)
        assertTrue(ReaderLayers(passageThread = true).coversPage)
    }

    @Test
    fun theLayersFollowTheSocialStateOfTheChapter() {
        val social = ChapterSocialState(
            comments = ChapterCommentsUiState(composerOpen = true),
            quote = ChapterQuoteUiState(blockIndex = BLOCK),
            passages = PassageSocialUiState(threadBlock = BLOCK, gifPickerOpen = true),
        )

        val expected = ReaderLayers(
            passageGifPicker = true,
            settings = true,
            commentComposer = true,
            quoteComposer = true,
            passageThread = true,
        )
        assertEquals(expected, ReaderLayers.of(settingsOpen = true, social = social))
    }

    @Test
    fun theReadingPercentIsUnknownUntilThePageIsMeasured() {
        assertEquals(UNMEASURED_PERCENT, readingPercent(scrollValue = 0, scrollMax = Int.MAX_VALUE))
        assertEquals(100, readingPercent(scrollValue = 0, scrollMax = 0))
        assertEquals(25, readingPercent(scrollValue = 250, scrollMax = 1000))
    }

    @Test
    fun onlyTheFirstOffsetOfABlockIsKept() = runTest {
        val focus = PassageFocus()

        focus.recordOffset(BLOCK, 300)
        focus.recordOffset(BLOCK, 120)

        assertEquals(300, focus.awaitOffset(BLOCK))
    }

    @Test
    fun theLastThreadBlockSurvivesTheThreadClosing() {
        val focus = PassageFocus()

        assertEquals(NO_BLOCK, focus.lastThreadBlock)
        focus.trackThreadBlock(BLOCK)
        focus.trackThreadBlock(null)

        assertEquals(BLOCK, focus.lastThreadBlock)
    }
}
