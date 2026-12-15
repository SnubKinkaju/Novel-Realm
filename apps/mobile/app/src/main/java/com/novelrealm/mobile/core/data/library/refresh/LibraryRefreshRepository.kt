// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.library.refresh

import com.novelrealm.client.api.LibraryNewsApi
import com.novelrealm.client.model.EditionNewsResponse
import com.novelrealm.client.model.HeldEditionRequest
import com.novelrealm.client.model.LibraryEditionResponse
import com.novelrealm.client.model.LibraryNewsRequest
import com.novelrealm.mobile.core.data.library.schedule.FetchDay
import com.novelrealm.mobile.core.data.library.schedule.FetchInterval
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.safeApiCall
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** The sources read at once, as Mihon's library update; the novels of one source are read one after the other. */
private const val SOURCES_AT_ONCE = 5

/** The editions one call of the news takes, as the server allows. */
private const val NEWS_PER_CALL = 500

/** What an update tells while it runs: the queue once built, then the novels being read on their sites. */
interface UpdateProgress {
    fun onQueued(queue: LibraryUpdateQueue) = Unit

    fun onProgress(updating: List<String>, done: Int, total: Int) = Unit
}

/** How a run of the update ended: nobody signed in, the server not answering, or done. */
sealed interface LibraryUpdateOutcome {
    data object SignedOut : LibraryUpdateOutcome

    data class Failed(val error: ApiResult.Error) : LibraryUpdateOutcome

    data class Done(val result: LibraryUpdateResult) : LibraryUpdateOutcome
}

/** The member signed in, the clock of the device and the dispatcher the sites are read on. */
class UpdateDevice(val account: () -> Long?, val clock: Clock, val io: CoroutineDispatcher)

/**
 * The update of the library, Mihon's `LibraryUpdateJob` with the server first. The queue is built as Mihon builds it,
 * then the server says what it holds of each edition: an edition a member checked at its site within the hour is taken
 * as the server holds it, and only the others are read on their sites, five sources at a time and one novel at a time
 * within a source, each report then giving the server what was new. The server's news after the reports are the new
 * chapters of the run, counted from the last chapter the member was told of.
 */
class LibraryRefreshRepository(
    private val news: LibraryNewsApi,
    private val sites: EditionSiteCheck,
    private val store: LibraryUpdateStore,
    private val settings: LibraryUpdateSettingsStore,
    private val device: UpdateDevice,
) {

    suspend fun update(scope: LibraryUpdateScope, progress: UpdateProgress): LibraryUpdateOutcome {
        val account = device.account() ?: return LibraryUpdateOutcome.SignedOut

        return when (val library = safeApiCall { news.editions() }) {
            is ApiResult.Error -> LibraryUpdateOutcome.Failed(library)
            is ApiResult.Success -> updateOf(account, library.data, scope, progress)
        }
    }

    private suspend fun updateOf(account: Long, library: List<LibraryEditionResponse>, scope: LibraryUpdateScope,
        progress: UpdateProgress): LibraryUpdateOutcome {
        val day = FetchDay(LocalDate.now(device.clock), device.clock.zone)
        val chosen = settings.settings.value
        val states = store.read(account)
        val nextUpdates = states.mapValues { it.value.fetch.nextUpdate }
        val context = QueueContext(chosen, account, nextUpdates, day.window.endInclusive)
        val queue = libraryUpdateQueue(library, scope, context)
        val run = UpdateRun(queue, states, day)

        progress.onQueued(queue)

        return when (val first = newsOf(run.held)) {
            is ApiResult.Error -> LibraryUpdateOutcome.Failed(first)
            is ApiResult.Success -> {
                val outcomes = checked(run, first.data, chosen.refreshMetadata, progress)

                store.write(account, states + outcomes.mapNotNull { it.state }.toMap())
                LibraryUpdateOutcome.Done(run.resultOf(outcomes))
            }
        }
    }

    private suspend fun checked(run: UpdateRun, first: Map<Long, EditionNewsResponse>, details: Boolean,
        progress: UpdateProgress): List<NovelOutcome> {
        val (trusted, stale) = run.queue.queued.partition { first[it.edition.id]?.recentlyChecked == true }
        val tracker = ProgressTracker(progress, run.queue.queued.size, trusted.size)
        val checks = checkSites(stale, first, details, tracker)
        val reported = checks.filterValues { it is SiteCheck.Reported }.keys
        val second = newsOf(run.held.filterKeys { it in reported }).dataOrNull().orEmpty()

        return trusted.map { run.outcomeOf(it, first[it.edition.id], null) } +
            stale.map { run.outcomeOf(it, second[it.edition.id], checks[it.edition.id]) }
    }

    private suspend fun checkSites(stale: List<LibraryEditionResponse>, first: Map<Long, EditionNewsResponse>,
        details: Boolean, tracker: ProgressTracker): Map<Long, SiteCheck> = coroutineScope {
        val semaphore = Semaphore(SOURCES_AT_ONCE)

        stale.groupBy { it.edition.source }.values.sortedByDescending { it.size }.map { inSource ->
            async {
                semaphore.withPermit {
                    inSource.map { novel ->
                        ensureActive()
                        tracker.track(novel.title) {
                            novel.edition.id to withContext(device.io) {
                                sites.check(novel, first[novel.edition.id], details)
                            }
                        }
                    }
                }
            }
        }.awaitAll().flatten().toMap()
    }

    /** What the server holds after [held], by edition, asked [NEWS_PER_CALL] editions at a time. */
    private suspend fun newsOf(held: Map<Long, Int?>): ApiResult<Map<Long, EditionNewsResponse>> {
        val answers = LinkedHashMap<Long, EditionNewsResponse>()

        for (chunk in held.entries.chunked(NEWS_PER_CALL)) {
            val request = LibraryNewsRequest(chunk.map { HeldEditionRequest(it.key, it.value) })

            when (val answer = safeApiCall { news.check(request) }) {
                is ApiResult.Error -> return answer
                is ApiResult.Success -> answer.data.editions.associateByTo(answers) { it.editionId }
            }
        }

        return ApiResult.Success(answers)
    }
}

/** What an update learnt of one novel: the state the next update reads, and its new chapters or its failure. */
private data class NovelOutcome(
    val state: Pair<Long, EditionUpdateRecord>? = null,
    val updated: UpdatedNovel? = null,
    val failure: UpdateFailure? = null,
)

/**
 * One run of the update: its queue, what the device kept of each edition, and the day it runs. The news of an edition
 * count from the last chapter the member was told of, or from the last the server held when the device first saw it.
 */
private class UpdateRun(val queue: LibraryUpdateQueue, val states: Map<Long, EditionUpdateRecord>, val day: FetchDay) {

    val held: Map<Long, Int?> = queue.queued.associate { novel ->
        novel.edition.id to (states[novel.edition.id]?.held ?: novel.latestChapterNumber)
    }

    fun resultOf(outcomes: List<NovelOutcome>) = LibraryUpdateResult(
        updated = outcomes.mapNotNull { it.updated },
        failures = outcomes.mapNotNull { it.failure },
        checked = queue.queued.size,
        skipped = queue.skipped.size,
    )

    fun outcomeOf(novel: LibraryEditionResponse, news: EditionNewsResponse?, check: SiteCheck?): NovelOutcome {
        val edition = novel.edition

        return when {
            check is SiteCheck.Failed ->
                NovelOutcome(failure = UpdateFailure(novel.novelId, novel.title, edition.source, check.error))
            news == null -> NovelOutcome()
            else -> found(novel, news, check as? SiteCheck.Reported)
        }
    }

    // A first sight of an edition the server held nothing of lists its back catalogue, which is not news, as in Mihon.
    private fun found(novel: LibraryEditionResponse, news: EditionNewsResponse,
        read: SiteCheck.Reported?): NovelOutcome {
        val id = novel.edition.id
        val uploads = read?.uploadDays.orEmpty()
        val kept = states[id]
        val chapters = news.newChapters.sortedBy { it.chapterNumber }
        val release = chapters.isNotEmpty() && (kept != null || novel.latestChapterNumber != null)
        val published = chapters.mapNotNull { it.publishedAt?.let(::dayOf) }
        val latest = listOfNotNull(held[id], chapters.lastOrNull()?.chapterNumber).maxOrNull()
        val releases = (kept ?: EditionUpdateRecord()).copy(held = latest)
            .withReleases(uploads + published, day.today.takeIf { release })
        val state = releases.scheduled(news.chapterCount ?: novel.totalChapters.toInt(), release)
        val updated = UpdatedNovel(novel.novelId, novel.title,
            chapters.map { FoundChapter(it.id, it.chapterNumber, it.sourceNumber, it.title) }, foundHere = read != null)

        return NovelOutcome(id to state, updated.takeIf { release })
    }

    /** As Mihon's sync of the chapters: the interval moves on a release, or when it was never worked out or is past. */
    private fun EditionUpdateRecord.scheduled(chapterCount: Int, release: Boolean): EditionUpdateRecord {
        val next = fetch.nextUpdate
        val stale = interval == 0 || next == null || next < day.window.start

        if (!release && !stale) return this

        return withFetch(FetchInterval.withFetchInterval(fetch, history(chapterCount), day, release))
    }

    private fun dayOf(instant: String): LocalDate? =
        runCatching { Instant.parse(instant).atZone(day.zone).toLocalDate() }.getOrNull()
}

/** Mihon's progress of the library update: the titles being read on their sites, and how many novels are done. */
private class ProgressTracker(private val progress: UpdateProgress, private val total: Int, done: Int) {

    private val updating = CopyOnWriteArrayList<String>()
    private val completed = AtomicInteger(done)

    suspend fun <T> track(title: String, block: suspend () -> T): T {
        updating += title
        progress.onProgress(updating.toList(), completed.get(), total)

        return try {
            block()
        } finally {
            updating -= title
            progress.onProgress(updating.toList(), completed.incrementAndGet(), total)
        }
    }
}
