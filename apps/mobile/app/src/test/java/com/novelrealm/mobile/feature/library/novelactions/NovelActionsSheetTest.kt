package com.novelrealm.mobile.ui.library

import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import org.junit.Assert.assertEquals
import org.junit.Test

class NovelActionsSheetTest {

    @Test
    fun theSubtitleJoinsTheAuthorAndTheUnreadChapters() {
        val novel = NovelDto(id = 1, title = "Dune", author = "Frank Herbert")

        assertEquals("Frank Herbert · 3 non lus", novelSubtitle(novel, unreadCount = 3))
    }

    @Test
    fun aNovelWithoutAuthorNorUnreadChapterIsUpToDate() {
        val novel = NovelDto(id = 1, title = "Dune", author = " ")

        assertEquals("À jour", novelSubtitle(novel, unreadCount = 0))
        assertEquals("2 non lus", novelSubtitle(novel, unreadCount = 2))
    }
}
