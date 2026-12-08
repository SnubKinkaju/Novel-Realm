// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.download

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.mobile.core.data.session.AccountKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

private const val PARTIAL_SUFFIX = ".part"
private const val LEGACY_FILE_NAME = "download-queue"
private const val LEGACY_KEY_ITEMS = "items"
private const val LEGACY_KEY_PAUSED = "paused"

// The journal is rewritten whole once it holds more than twice the lines of the queue, plus this margin.
private const val COMPACTION_FACTOR = 2
private const val COMPACTION_MARGIN = 64

private val queueJson = Json { ignoreUnknownKeys = true }

/** A line of the journal: a chapter written at its rank, a chapter removed, or the queue paused or resumed. */
@Serializable
internal data class QueueRecord(
    val put: RankedDownload? = null,
    val remove: Long? = null,
    val paused: Boolean? = null,
)

/** A chapter of the queue and its place: the queue reads back in the order of the ranks. */
@Serializable
internal data class RankedDownload(val rank: Long, val download: ChapterDownload)

/**
 * The queue kept on the device, so that it outlives the app and the process. As Mihon's DownloadStore keeps a key per
 * download, a change writes only the chapters it touched, as lines appended to a journal: a chapter that starts or
 * progresses writes nothing, one that ends writes one line. The journal is rewritten whole only once it holds twice
 * the queue, so that the writes of a queue stay in proportion to its chapters. Its calls block on the disk and come
 * from one writer at a time.
 */
class DownloadQueueStore internal constructor(
    journalFile: File?,
    private val legacy: SharedPreferences?,
    private val journalOf: ((AccountKey?) -> File?)? = null,
) {

    /** Closed until [open] names the journal of an account: [journalOf] gives it, null signed out. */
    constructor(context: Context, journalOf: (AccountKey?) -> File?) :
        this(null, context.getSharedPreferences(LEGACY_FILE_NAME, Context.MODE_PRIVATE), journalOf)

    @Volatile private var journal: QueueJournal? = journalFile?.let(::QueueJournal)
    private val written = HashMap<Long, Written>()
    private var paused = false

    /** Whether a journal keeps the queue: signed out, the queue has nowhere to go and nothing is queued. */
    val isOpen: Boolean get() = journal != null

    /** The queue of [account] from now on, which [read] then gives; without accounts, the journal stays. */
    fun open(account: AccountKey?) {
        val journalOf = journalOf ?: return

        journal = journalOf(account)?.let(::QueueJournal)
        written.clear()
        paused = false
    }

    fun read(): DownloadQueue {
        val journal = journal ?: return DownloadQueue()

        if (journal.exists) journal.replay(::replayRecord) else legacy?.let(::migrate)

        val items = written.values.sortedBy { it.rank }.map { it.saved }

        return DownloadQueue(items, paused).restored()
    }

    /** The progress of a chapter is not kept: a chapter restored starts over. */
    fun write(queue: DownloadQueue) {
        val journal = journal ?: return
        val records = changes(queue)

        if (records.isEmpty()) return

        if (journal.broken || journal.lines + records.size > COMPACTION_FACTOR * written.size + COMPACTION_MARGIN) {
            compact()
        } else {
            journal.append(records)
        }
    }

    /** What changed since the last write, which [written] now holds. */
    private fun changes(queue: DownloadQueue): List<QueueRecord> {
        val records = mutableListOf<QueueRecord>()
        val present = queue.items.mapTo(HashSet(queue.items.size)) { it.chapterId }
        val ranks = ranks(queue.items)

        if (queue.paused != paused) records += QueueRecord(paused = queue.paused)
        paused = queue.paused
        written.keys.filterNot { it in present }.forEach { id ->
            written.remove(id)
            records += QueueRecord(remove = id)
        }

        queue.items.forEachIndexed { position, item -> put(item, ranks[position])?.let { records += it } }

        return records
    }

    /** The record of a chapter whose saved form or rank changed; null when the journal already holds it. */
    private fun put(item: ChapterDownload, rank: Long): QueueRecord? {
        val before = written[item.chapterId]

        if (before != null && before.seen === item && before.rank == rank) return null

        val saved = item.saved()

        written[item.chapterId] = Written(rank, saved, item)

        return QueueRecord(put = RankedDownload(rank, saved))
            .takeIf { before == null || before.rank != rank || before.saved != saved }
    }

    /**
     * The ranks of the chapters, in the order of the queue: those written keep theirs and the new ones follow. A move
     * that breaks that order ranks the whole queue again.
     */
    private fun ranks(items: List<ChapterDownload>): LongArray {
        var next = written.values.maxOfOrNull { it.rank } ?: -1L
        val ranks = LongArray(items.size) { written[items[it].chapterId]?.rank ?: ++next }
        val ordered = (1 until ranks.size).all { ranks[it] > ranks[it - 1] }

        return if (ordered) ranks else LongArray(items.size) { it.toLong() }
    }

    private fun replayRecord(record: QueueRecord) {
        record.put?.let { written[it.download.chapterId] = Written(it.rank, it.download, it.download) }
        record.remove?.let { written.remove(it) }
        record.paused?.let { paused = it }
    }

    /** The queue an older version kept in its preferences moves to the journal once, then leaves them. */
    private fun migrate(preferences: SharedPreferences) {
        val journal = journal ?: return
        val items = try {
            preferences.getString(LEGACY_KEY_ITEMS, null)?.let { queueJson.decodeFromString(legacySerializer, it) }
        } catch (_: SerializationException) {
            null
        }

        if (items.isNullOrEmpty() && !preferences.getBoolean(LEGACY_KEY_PAUSED, false)) return

        changes(DownloadQueue(items.orEmpty(), preferences.getBoolean(LEGACY_KEY_PAUSED, false)))
        compact()

        if (!journal.broken) preferences.edit { clear() }
    }

    /** The journal rewritten as the queue alone. */
    private fun compact() {
        val journal = journal ?: return
        val snapshot = written.values.sortedBy { it.rank }.map { QueueRecord(put = RankedDownload(it.rank, it.saved)) }

        journal.rewrite(listOf(QueueRecord(paused = paused)) + snapshot)
    }

    private companion object {
        val legacySerializer = ListSerializer(ChapterDownload.serializer())
    }
}

/**
 * The file of the journal, a record a line: its lines read back, appended, or rewritten whole. A line cut short by
 * the end of the process reads as nothing, and the next write rewrites the journal whole. So does a last line cut
 * just before its end: whole, it reads, but the next line appended would join it.
 */
private class QueueJournal(private val file: File) {
    /** The lines the journal holds. */
    var lines = 0
        private set

    /** Whether the journal is behind the queue or cut short, so that only a rewrite brings it back. */
    var broken = false
        private set

    val exists: Boolean get() = file.isFile

    fun replay(apply: (QueueRecord) -> Unit) {
        broken = try {
            file.useLines { all -> all.forEach { replayLine(it, apply) } }
            broken || !endsWithLine()
        } catch (_: IOException) {
            true
        }
    }

    fun append(records: List<QueueRecord>) = guard {
        file.appendText(records.joinToString("") { encode(it) })
        lines += records.size
    }

    /** The journal rewritten as [records], beside it then renamed, so that a cut never leaves half of it. */
    fun rewrite(records: List<QueueRecord>) = guard {
        val partial = File(file.path + PARTIAL_SUFFIX)

        file.parentFile?.mkdirs()
        partial.writeText(records.joinToString("") { encode(it) })

        if (!partial.renameTo(file)) throw IOException("Cannot write ${file.name}")
        lines = records.size
    }

    private fun replayLine(line: String, apply: (QueueRecord) -> Unit) {
        val record = decode(line)

        lines++

        if (record == null) broken = true else apply(record)
    }

    private fun endsWithLine(): Boolean = RandomAccessFile(file, "r").use { opened ->
        val length = opened.length()

        if (length > 0) opened.seek(length - 1)

        length == 0L || opened.read() == '\n'.code
    }

    private fun decode(line: String): QueueRecord? = try {
        queueJson.decodeFromString(QueueRecord.serializer(), line)
    } catch (_: SerializationException) {
        null
    }

    /** A write the disk refused leaves the journal behind the queue: the next write rewrites it whole. */
    private fun guard(write: () -> Unit) {
        broken = try {
            write()
            false
        } catch (_: IOException) {
            true
        }
    }

    private fun encode(record: QueueRecord): String = queueJson.encodeToString(QueueRecord.serializer(), record) + "\n"
}

/** A chapter as the journal holds it, at its [rank], and the last value of it the queue gave, [seen]. */
private class Written(val rank: Long, val saved: ChapterDownload, val seen: ChapterDownload)

/** What survives the process: a chapter downloading starts over, from nothing. */
private fun ChapterDownload.saved(): ChapterDownload = copy(
    state = if (state == DownloadPhase.DOWNLOADING) DownloadPhase.QUEUED else state,
    progress = 0,
)
