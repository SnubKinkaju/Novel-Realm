package com.novelrealm.mobile.feature.novel.header

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Schedule
import com.novelrealm.client.model.NovelStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class NovelHeaderTest {

    // A status a newer server adds is not shown as ongoing: the plain book claims nothing.
    @Test
    fun aStatusThisVersionDoesNotKnowGetsTheNeutralIcon() {
        assertEquals(Icons.AutoMirrored.Filled.MenuBook, statusIcon(NovelStatus.UNKNOWN_DEFAULT_OPEN_API))
        assertEquals(Icons.Filled.Schedule, statusIcon(NovelStatus.ONGOING))
    }

    @Test
    fun anUnknownStatusWithoutChaptersLeavesTheLineEmpty() {
        assertEquals("", statusLine(NovelStatus.UNKNOWN_DEFAULT_OPEN_API, chapterCount = 0))
        assertEquals("12 ch.", statusLine(NovelStatus.UNKNOWN_DEFAULT_OPEN_API, chapterCount = 12))
    }
}
