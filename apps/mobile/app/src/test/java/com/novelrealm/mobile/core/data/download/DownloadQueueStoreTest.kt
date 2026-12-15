package com.novelrealm.mobile.core.data.download

import androidx.core.content.edit
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val NOW = 1_000_000L

class DownloadQueueStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val journal: File get() = folder.root.resolve("queue.journal")

    private fun download(id: Long) = ChapterDownload(1L, "Roman", id, id.toInt(), "")

    private fun store() = DownloadQueueStore(journal, null).also { it.read() }

    /** The lines a write put on the disk: those appended, or the whole journal when it was rewritten smaller. */
    private fun DownloadQueueStore.linesWritten(queue: DownloadQueue): Int {
        val before = if (journal.isFile) journal.readLines().size else 0

        write(queue)

        val after = journal.readLines().size

        return if (after >= before) after - before else after
    }

    @Test
    fun theQueueReadsBackInItsOrderWithItsPauseAndItsAttempts() {
        val queue = DownloadQueue().enqueue((1L..5L).map(::download))
            .moveToTop(4L)
            .started(2L)
            .failed(2L, counted = true)
            .pause()

        store().write(queue)

        val restored = DownloadQueueStore(journal, null).read()

        assertEquals(listOf(4L, 1L, 2L, 3L, 5L), restored.items.map { it.chapterId })
        assertTrue(restored.paused)
        assertEquals(1, restored.items.first { it.chapterId == 2L }.attempts)
    }

    @Test
    fun aChapterThatStartsWritesNothingAndOneThatEndsWritesOneLine() {
        val store = store()
        val queue = DownloadQueue().enqueue((1L..200L).map(::download))

        store.write(queue)

        val started = queue.started(1L).progressed(1L, 50)

        assertEquals(0, store.linesWritten(started))
        assertEquals(1, store.linesWritten(started.completed(1L)))
    }

    @Test
    fun theWritesOfABatchStayInProportionToItsChapters() {
        val store = store()
        var queue = DownloadQueue().enqueue((1L..200L).map(::download))
        var lines = store.linesWritten(queue)

        while (queue.items.isNotEmpty()) {
            queue.nextToStart(NOW).forEach { queue = queue.started(it.chapterId) }
            lines += store.linesWritten(queue)
            queue = queue.completed(queue.running.first().chapterId)
            lines += store.linesWritten(queue)
        }

        assertTrue("$lines lines for 200 chapters", lines <= 3 * 200)
        assertEquals(DownloadQueue(), DownloadQueueStore(journal, null).read())
    }

    @Test
    fun aQueueKeptByAnEarlierVersionMovesToTheJournal() {
        val preferences = InMemorySharedPreferences()
        val legacy = listOf(download(1L), download(2L).copy(state = DownloadPhase.DOWNLOADING, progress = 40))

        preferences.edit {
            putString("items", Json.encodeToString(ListSerializer(ChapterDownload.serializer()), legacy))
            putBoolean("paused", true)
        }

        val queue = DownloadQueueStore(journal, preferences).read()

        assertEquals(listOf(download(1L), download(2L)), queue.items)
        assertTrue(queue.paused)
        assertNull(preferences.getString("items", null))
        assertEquals(queue, DownloadQueueStore(journal, null).read())
    }

    @Test
    fun aLineCutShortByTheEndOfTheProcessIsLeftOut() {
        store().write(DownloadQueue().enqueue(listOf(download(1L), download(2L))))
        journal.appendText("""{"put":{"rank":""")

        val store = DownloadQueueStore(journal, null)

        assertEquals(listOf(1L, 2L), store.read().items.map { it.chapterId })

        store.write(DownloadQueue().enqueue(listOf(download(1L))))

        assertEquals(listOf(1L), DownloadQueueStore(journal, null).read().items.map { it.chapterId })
    }

    @Test
    fun aLastLineCutJustBeforeItsEndIsNotJoinedByTheNextOne() {
        store().write(DownloadQueue().enqueue(listOf(download(1L), download(2L))))
        journal.writeText(journal.readText().removeSuffix("\n"))

        val store = DownloadQueueStore(journal, null)

        store.write(store.read().enqueue(listOf(download(3L))))

        assertEquals(listOf(1L, 2L, 3L), DownloadQueueStore(journal, null).read().items.map { it.chapterId })
    }
}
