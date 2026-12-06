package com.novelrealm.mobile.core.data.updates

import com.novelrealm.client.model.UpdateEntryResponse
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdatesSnapshotStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private var account: Long? = 7L

    private fun store() = UpdatesSnapshotStore(folder.root, { account }, Json { ignoreUnknownKeys = true },
        UnconfinedTestDispatcher())

    private fun update(id: Long) = UpdateEntryResponse(chapterId = id, chapterNumber = id.toInt(), chapterTitle = "",
        novelId = 1L, novelTitle = "Roman", novelCoverImageUrl = null, read = false, bookmarked = false,
        scrollPosition = 0, publishedAt = "2026-12-05T10:00:00Z")

    @Test
    fun theNewestUpdatesComeBackForTheSameAccountOnly() = runTest {
        store().write((1L..KEPT_UPDATES + 5L).map(::update), owner = 7L)

        val kept = store().read()?.map { it.chapterId }

        account = 8L

        val other = store().read()

        assertEquals((1L..KEPT_UPDATES.toLong()).toList(), kept)
        assertNull(other)
    }

    @Test
    fun anAnswerThatLandsAfterASwitchOfAccountIsNotKept() = runTest {
        val owner = store().owner()

        account = 8L
        store().write(listOf(update(1L)), owner)

        val switched = store().read()

        account = 7L

        assertNull(switched)
        assertNull(store().read())
    }

    @Test
    fun aDamagedSnapshotReadsAsNone() = runTest {
        folder.newFolder("7").resolve("updates.json").writeText("{not json")

        assertNull(store().read())
    }
}
