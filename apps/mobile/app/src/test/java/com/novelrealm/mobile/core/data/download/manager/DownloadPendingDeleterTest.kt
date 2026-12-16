package com.novelrealm.mobile.core.data.download.manager

import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.database.networkNovel
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPendingDeleterTest {

    private val file = File(Files.createTempDirectory("pending").toFile(), "pending.json")

    private val river = networkNovel("A River").copy(id = 1)

    private val forest = networkNovel("A Forest").copy(id = 2)

    @Test
    fun theChaptersOfANovelAreGatheredOnceEach() {
        val deleter = DownloadPendingDeleter(file)

        deleter.addChapters(listOf(networkChapter(1, 1), networkChapter(1, 2)), river)
        deleter.addChapters(listOf(networkChapter(1, 2), networkChapter(1, 3)), river)
        deleter.addChapters(listOf(networkChapter(2, 1)), forest)

        assertEquals(listOf(PendingDeletion(river.source, river.url, listOf("/chapter/1", "/chapter/2", "/chapter/3")),
            PendingDeletion(forest.source, forest.url, listOf("/chapter/1"))), deleter.getPendingChapters())
    }

    @Test
    fun theChaptersOutliveARestartAndAreForgottenOnceGiven() {
        DownloadPendingDeleter(file).addChapters(listOf(networkChapter(1, 4)), river)

        val restarted = DownloadPendingDeleter(file)

        assertEquals(listOf("/chapter/4"), restarted.getPendingChapters().single().chapterUrls)
        assertTrue(restarted.getPendingChapters().isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun aDamagedFileIsReadAsNothingToDelete() {
        file.writeText("{not json")

        assertTrue(DownloadPendingDeleter(file).getPendingChapters().isEmpty())
    }
}
