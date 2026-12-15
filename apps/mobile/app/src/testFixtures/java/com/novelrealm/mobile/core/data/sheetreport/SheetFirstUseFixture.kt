package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.api.LibraryFilingApi
import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.library.FIXTURE_INSTANT
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FakeNovelReadingApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.session.AccountKey
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/** Where the sheets of a fixture wait, and what its coroutines run in. */
class SheetFixtureContext(val folder: File, val scope: CoroutineScope, val dispatcher: CoroutineDispatcher)

/**
 * The server behind the first use of a novel of a site, every API faked: the sheets, the page of the server's novel
 * the hand-over loads, the marks of the reading, the library and its shelves. The sheets wait for the account
 * [ACCOUNT], signed in. [pageCalls] lists the calls of the page of the server's novel and of the marks, in order.
 */
class SheetFirstUseFixture(context: SheetFixtureContext, siteKeyOf: (Long) -> String?) {

    val pageCalls = mutableListOf<String>()

    val sheets = FakeSheetApi()
    val novels = FakeNovelApi().apply {
        onFindById = {
            pageCalls += "GET /api/novels/$it"
            novelDetailResponse(it)
        }
    }

    val chapters = FakeChapterApi().apply {
        onFindAllByNovel = {
            pageCalls += "GET /api/chapters/novel/$it"
            emptyList()
        }
    }

    val reading = FakeNovelReadingApi()
    val library = LibraryScreenApiStub()
    val categories = FakeCategoryApi()

    /** The novels added to the library, as `POST /api/library` received them. */
    val added = mutableListOf<AddLibraryEntryRequest>()

    /** The filings `PUT /api/library/{id}` and its replacement received, in order. */
    val filed = mutableListOf<FilingRequest>()

    /** The entry of the library the filing reads, on no shelf until a filing puts it on some. */
    var entry: LibraryItemResponse? = null

    val entries = FakeLibraryEntryApi().apply {
        onAdd = { request ->
            added += request
            entry = entry ?: itemOf(request.novelId)
            libraryEntry(followedNovel(request.novelId))
        }
    }

    val filingApi: LibraryFilingApi = object : LibraryFilingApi by library {
        override suspend fun get(novelId: Long) = entry ?: throw IOException("No entry")

        override suspend fun add(novelId: Long, filingRequest: FilingRequest) = file(novelId, filingRequest)

        override suspend fun replace(novelId: Long, filingRequest: FilingRequest) = file(novelId, filingRequest)
    }

    val pending = PendingSheetStore(context.folder, context.scope, context.dispatcher).apply {
        onSessionStarted(ACCOUNT)
    }

    val reports = SheetReportRepository(sheets, pending, context.dispatcher)
    val lookup = SheetLookupRepository(sheets, siteKeyOf, context.scope)
    val filing = ShelfFilingRepository(filingApi, library, library, categories)
    val libraryRepository = LibraryRepository(entries)

    /** The chapters the reader opens, and the marks of the member it opens them with. */
    val chapterRepository = ChapterRepository(chapters)
    val marks = ChapterActivityRepository(
        progressRepository = ProgressRepository(FakeChapterProgressApi().apply {
            onNovelProgress = {
                pageCalls += "GET /api/progress/novels/$it"
                emptyList()
            }
        }),
        favoriteRepository = FavoriteRepository(FakeChapterFavoriteApi().apply {
            onListForNovel = {
                pageCalls += "GET /api/favorites/novels/$it"
                emptyList()
            }
        }),
    )

    val firstUse = SheetFirstUseRepository(reports, lookup,
        ServerNovelPage(NovelRepository(novels), chapterRepository, marks), NovelReadingRepository(reading),
        SheetShelving(libraryRepository, filing))

    private fun file(novelId: Long, request: FilingRequest): LibraryItemResponse {
        filed += request

        val shelves = request.placement?.categoryIds ?: entry?.categoryIds.orEmpty()

        return (entry ?: itemOf(novelId)).copy(categoryIds = shelves).also { entry = it }
    }

    companion object {
        val ACCOUNT = AccountKey("7")
    }
}

private fun itemOf(novelId: Long) = LibraryItemResponse(FIXTURE_INSTANT, emptyList(), "version", followedNovel(novelId),
    0, ReadingStatus.PLAN_TO_READ, 0)
