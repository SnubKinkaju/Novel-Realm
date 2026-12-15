package com.novelrealm.mobile.core.data.library.refresh

import com.novelrealm.mobile.core.data.library.schedule.FetchPlan
import com.novelrealm.mobile.core.data.library.schedule.ReleaseHistory
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** The release days kept per edition: Mihon reads at most forty, for the batches. */
private const val KEPT_DAYS = 40

/**
 * What the device knows of an edition between two updates, as Mihon keeps it in its database: the highest chapter
 * number the member was told of, which the next news count from, the next day it is expected to release on and its
 * interval, and the days it released on, as epoch days, newest first.
 */
@Serializable
data class EditionUpdateRecord(
    val held: Int? = null,
    val nextUpdate: Long? = null,
    val interval: Int = 0,
    val uploadDays: List<Long> = emptyList(),
    val fetchDays: List<Long> = emptyList(),
) {
    val fetch: FetchPlan get() = FetchPlan(nextUpdate?.let(Instant::ofEpochMilli), interval)

    fun history(chapterCount: Int) = ReleaseHistory(uploadDays.map(LocalDate::ofEpochDay),
        fetchDays.map(LocalDate::ofEpochDay), chapterCount)

    fun withFetch(state: FetchPlan) = copy(nextUpdate = state.nextUpdate?.toEpochMilli(), interval = state.interval)

    /** The days [uploads] and [found] added to those kept, the newest kept first. */
    fun withReleases(uploads: Collection<LocalDate>, found: LocalDate?) = copy(
        uploadDays = recent(uploadDays + uploads.map(LocalDate::toEpochDay)),
        fetchDays = recent(fetchDays + listOfNotNull(found?.toEpochDay())),
    )
}

private fun recent(days: List<Long>) = days.distinct().sortedDescending().take(KEPT_DAYS)

/**
 * Keeps [EditionUpdateRecord] of each edition of a member's library, a file per account under [root], so that another
 * member signed in on the device starts from nothing. A file that cannot be read only costs the next update its
 * schedule: every edition is then checked, and the news count from what the server holds.
 */
class LibraryUpdateStore(private val root: () -> File?, private val dispatcher: CoroutineDispatcher) {

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(Long.serializer(), EditionUpdateRecord.serializer())
    private val lock = Mutex()

    suspend fun read(account: Long): Map<Long, EditionUpdateRecord> = lock.withLock {
        withContext(dispatcher) {
            try {
                fileOf(account)?.takeIf { it.isFile }?.let { json.decodeFromString(serializer, it.readText()) }
            } catch (_: IOException) {
                null
            } catch (_: SerializationException) {
                null
            }.orEmpty()
        }
    }

    /** Written aside then renamed, so that a read never meets half a file. */
    suspend fun write(account: Long, states: Map<Long, EditionUpdateRecord>) = lock.withLock {
        withContext(dispatcher) {
            val file = fileOf(account) ?: return@withContext

            try {
                file.parentFile?.mkdirs()

                val draft = File(file.parentFile, "${file.name}.part")

                draft.writeText(json.encodeToString(serializer, states))
                draft.renameTo(file)
            } catch (_: IOException) {
                // The next update checks every edition again.
            }
        }
    }

    private fun fileOf(account: Long): File? = root()?.let { File(it, "$account.json") }
}
