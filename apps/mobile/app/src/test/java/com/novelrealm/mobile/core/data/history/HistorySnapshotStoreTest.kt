package com.novelrealm.mobile.core.data.history

import com.novelrealm.mobile.core.data.reading.historyEntry
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HistorySnapshotStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var account: Long? = 1L
    private val store by lazy { HistorySnapshotStore(folder.root, { account }, Json, UnconfinedTestDispatcher()) }

    @Test
    fun theLastFirstPageIsReadBack() = runTest {
        val page = listOf(historyEntry(chapterId = 10, novelId = 1), historyEntry(chapterId = 20, novelId = 2))

        store.write(page)

        assertEquals(page, store.read())
    }

    @Test
    fun anotherAccountReadsNoPage() = runTest {
        store.write(listOf(historyEntry(chapterId = 10, novelId = 1)))

        account = 2L

        assertNull(store.read())
    }

    @Test
    fun aSessionWithoutAnAccountKeepsNothing() = runTest {
        account = null
        store.write(listOf(historyEntry(chapterId = 10, novelId = 1)))

        assertNull(store.read())
        assertEquals(0, folder.root.listFiles().orEmpty().size)
    }
}
