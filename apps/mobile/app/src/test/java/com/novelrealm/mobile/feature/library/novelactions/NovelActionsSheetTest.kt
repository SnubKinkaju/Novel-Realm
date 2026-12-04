package com.novelrealm.mobile.feature.library.novelactions

import com.novelrealm.mobile.core.data.library.followedNovel
import org.junit.Assert.assertEquals
import org.junit.Test

class NovelActionsSheetTest {

    @Test
    fun theSubtitleJoinsTheAuthorAndTheUnreadChapters() {
        val novel = followedNovel(id = 1, title = "Dune").copy(author = "Frank Herbert")

        assertEquals("Frank Herbert · 3 non lus", novelSubtitle(novel, unreadCount = 3))
    }

    @Test
    fun aNovelWithoutAuthorNorUnreadChapterIsUpToDate() {
        val novel = followedNovel(id = 1, title = "Dune").copy(author = " ")

        assertEquals("À jour", novelSubtitle(novel, unreadCount = 0))
        assertEquals("2 non lus", novelSubtitle(novel, unreadCount = 2))
    }
}
