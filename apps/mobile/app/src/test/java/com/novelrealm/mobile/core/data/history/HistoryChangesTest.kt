package com.novelrealm.mobile.core.data.history

import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryMembership
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FakeNovelReadingApi
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryChangesTest {
    private val changes = HistoryChanges()

    @Test
    fun readMarksOfANovelChangeTheHistoryAndBookmarksDoNot() = runTest {
        val reading = NovelReadingRepository(FakeNovelReadingApi(), changes = changes)

        reading.mark(1, listOf(10, 11), enabled = true, bookmark = false)
        reading.mark(1, listOf(10), enabled = false, bookmark = false)
        reading.mark(1, listOf(12), enabled = true, bookmark = true)

        assertEquals(2L, changes.version)
    }

    @Test
    fun theMarksOfALibrarySelectionChangeTheHistory() = runTest {
        val api = LibraryScreenApiStub()
        val browse = LibraryBrowseRepository(api, api, api, api::resume, LibraryMembership(account = { null }), changes)

        browse.mark(listOf(1, 2), "preview")

        assertEquals(1L, changes.version)
    }

    @Test
    fun everyReadingTheReaderSendsChangesTheHistoryEvenWhenItFails() = runTest {
        val api = FakeChapterProgressApi().apply { onFinish = { throw IOException("offline") } }
        val progress = ProgressRepository(api, changes = changes)

        progress.open(5)
        progress.finish(5)

        assertEquals(2L, changes.version)
    }
}
