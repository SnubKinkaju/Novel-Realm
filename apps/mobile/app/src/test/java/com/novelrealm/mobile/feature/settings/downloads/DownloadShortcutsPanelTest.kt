package com.novelrealm.mobile.feature.settings.downloads

import com.novelrealm.mobile.core.data.download.ChapterDownload
import com.novelrealm.mobile.core.data.download.DownloadQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadShortcutsPanelTest {

    private val queue = DownloadQueue(listOf(ChapterDownload(1L, "Roman", 1L, 1, ""),
        ChapterDownload(1L, "Roman", 2L, 2, "")))

    @Test
    fun summarisesTheQueueAsMihonsMoreTab() {
        assertNull(queueSummary(DownloadQueue()))
        assertEquals("2 restants", queueSummary(queue))
        assertEquals("En pause • 2 restants", queueSummary(queue.copy(paused = true)))
    }
}
