package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.api.SheetApi
import com.novelrealm.client.model.SheetAddressRequest
import com.novelrealm.client.model.SheetLookupRequest
import com.novelrealm.client.model.SheetLookupResponse
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.addressOf
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** As many pages as `POST /api/sheets/lookup` takes in one call. */
internal const val LOOKUP_BATCH = 50

/** The pages asked within this time are not asked again: a browse scrolled back and forth asks each once. */
private const val ASKED_FRESH_MILLIS = 5 * 60_000L

/** The pages asked at once by the rows that appear together, a page of a browse or the sources of a search. */
private const val GATHER_MILLIS = 50L

/**
 * Beyond as many pages asked, the oldest answers are forgotten and asked again when they show; so are the oldest pages
 * the server knows, which a long browse would otherwise gather for the life of the app.
 */
private const val ASKED_KEPT = 2_000

/** A novel at its [url] on the source [sourceId], as Explorer lists it. */
data class SourcePage(val sourceId: Long, val url: String)

/** What the server knows of a page: its work and edition, the work's rating and how many members read it. */
data class KnownNovel(
    val novelId: Long,
    val editionId: Long,
    val averageRating: Double = 0.0,
    val ratingCount: Long = 0,
    val readerCount: Long = 0,
)

/**
 * Which novels of Explorer the server knows, as Mihon shows those in the library: the rows that show ask together, in
 * calls of at most [LOOKUP_BATCH] pages, and an answer stays [ASKED_FRESH_MILLIS] before the page is asked again. A
 * failed call is asked again the next time its rows show. [siteKeyOf] names the site file of a source, which the server
 * knows the source by.
 */
class SheetLookupRepository(
    private val api: SheetApi,
    private val siteKeyOf: (sourceId: Long) -> String?,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val state = MutableStateFlow<Map<SourcePage, KnownNovel>>(emptyMap())

    /** The pages the server knows among those asked. */
    val known: StateFlow<Map<SourcePage, KnownNovel>> = state.asStateFlow()

    private val askedAt = ConcurrentHashMap<SourcePage, Long>()
    private val queue = LinkedHashSet<SourcePage>()
    private var gathering = false

    /** Asks the server about [pages] in a moment, together with the pages other rows ask meanwhile. */
    fun lookUp(pages: Collection<SourcePage>) {
        val fresh = pages.filterNot(::askedRecently)

        if (fresh.isEmpty()) return

        val start = synchronized(queue) {
            queue.addAll(fresh)

            val idle = !gathering
            gathering = true
            idle
        }

        if (start) scope.launch { gatherThenAsk() }
    }

    /** What the server knows of [page], asked now unless it answered lately; null when it knows nothing of it. */
    suspend fun lookUpNow(page: SourcePage): KnownNovel? {
        if (!askedRecently(page)) ask(listOf(page))

        return state.value[page]
    }

    /** A page just reported is known, with the counts the server gave last. */
    fun remember(page: SourcePage, reported: ReportedSheet) {
        askedAt[page] = clock()
        state.update { known ->
            val before = known[page]
            val now = before?.copy(novelId = reported.novelId, editionId = reported.editionId)
                ?: KnownNovel(reported.novelId, reported.editionId)

            forgetOldest(known - page + (page to now))
        }
    }

    private fun askedRecently(page: SourcePage): Boolean =
        askedAt[page]?.let { clock() - it < ASKED_FRESH_MILLIS } == true

    private suspend fun gatherThenAsk() {
        delay(GATHER_MILLIS)

        var batch = nextBatch()

        while (batch.isNotEmpty()) {
            ask(batch)
            batch = nextBatch()
        }
    }

    /** The next pages to ask; none ends the gathering, under the same lock as a page queued meanwhile. */
    private fun nextBatch(): List<SourcePage> = synchronized(queue) {
        val batch = queue.take(LOOKUP_BATCH)

        queue.removeAll(batch.toSet())

        if (batch.isEmpty()) gathering = false
        batch
    }

    private suspend fun ask(pages: List<SourcePage>) {
        val byAddress = pages.mapNotNull { page ->
            siteKeyOf(page.sourceId)?.let { key -> SheetAddressRequest(addressOf(page.url), key) to page }
        }.toMap()

        if (byAddress.isEmpty()) return

        val answer = safeApiCall { api.lookup(SheetLookupRequest(byAddress.keys.toList())) }

        if (answer !is ApiResult.Success) return

        val now = clock()

        if (askedAt.size > ASKED_KEPT) askedAt.clear()
        byAddress.values.forEach { askedAt[it] = now }

        val found = answer.data.mapNotNull { known ->
            byAddress[SheetAddressRequest(known.address, known.source)]?.let { it to known.knownNovel() }
        }

        // Most answers find nothing the server knows: the map of every known page is then neither copied nor emitted.
        if (found.isNotEmpty()) state.update { known -> forgetOldest(known - found.map { it.first }.toSet() + found) }
    }

    /** Keeps the [ASKED_KEPT] pages answered last; an older one is forgotten, and asked again when it shows. */
    private fun forgetOldest(known: Map<SourcePage, KnownNovel>): Map<SourcePage, KnownNovel> {
        if (known.size <= ASKED_KEPT) return known

        val forgotten = known.keys.take(known.size - ASKED_KEPT).toSet()

        forgotten.forEach(askedAt::remove)

        return known - forgotten
    }
}

private fun SheetLookupResponse.knownNovel() = KnownNovel(novelId, editionId, averageRating, ratingCount, readerCount)
