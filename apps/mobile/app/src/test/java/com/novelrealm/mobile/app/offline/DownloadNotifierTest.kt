package com.novelrealm.mobile.app.offline

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chaptertext.SiteFailure
import com.novelrealm.mobile.core.data.download.ChapterDownload
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadNotifierTest {

    private fun failedWith(reason: String?) = ChapterDownload(1, "Aube", 10, 10, "", failure = reason)

    @Test
    fun aChapterTheQueueGaveUpOnSaysWhatTheSiteDidAsTheReaderSaysIt() {
        assertEquals(listOf(R.string.reader_site_locked_message, R.string.reader_site_down_message),
            listOf(SiteFailure.LOCKED, SiteFailure.DOWN).map { failedWith(it.code).failureMessage() })
    }

    @Test
    fun anyOtherFailureIsMihonsUnexpectedError() {
        assertEquals(listOf(R.string.notification_download_unknown_error_message,
            R.string.notification_download_unknown_error_message),
            listOf(failedWith(null), failedWith("CHAPTER_NOT_FOUND")).map { it.failureMessage() })
    }
}
