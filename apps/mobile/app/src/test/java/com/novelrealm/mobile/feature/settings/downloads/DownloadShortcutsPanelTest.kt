package com.novelrealm.mobile.feature.settings.downloads

import com.novelrealm.mobile.core.data.download.ChapterDownload
import com.novelrealm.mobile.core.data.download.DownloadQueue
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadShortcutsPanelTest {

    private val queue = DownloadQueue(listOf(ChapterDownload(1L, "Roman", 1L, 1, ""),
        ChapterDownload(1L, "Roman", 2L, 2, "")))

    @Test
    fun summarisesTheQueueAsMihonsMoreTab() {
        assertNull(queueSummary(DownloadQueue()))

        val remaining = UiText.Plural(R.plurals.settings_download_remaining, 2)
        assertEquals(remaining, queueSummary(queue))
        assertEquals(UiText.Resource(R.string.settings_download_paused_message, listOf(remaining)),
            queueSummary(queue.copy(paused = true)))
    }
}
