package com.novelrealm.mobile.feature.explore.shelving

import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.entry.flatMap
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.library.shelf.missingShelfEntry
import com.novelrealm.mobile.core.data.membership.ShelfUndo
import com.novelrealm.mobile.core.data.membership.ShelfUndoWriter
import com.novelrealm.mobile.core.data.sheetreport.SheetFirstUseRepository
import com.novelrealm.mobile.core.data.sheetreport.SheetReport
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SourceNovelRepository
import com.novelrealm.mobile.core.network.ApiResult

/** What became of a novel of a site held in a browse to be added: reported, or why not. */
internal sealed interface HeldSheet {
    data class Reported(val sheet: ReportedSheet) : HeldSheet

    /** The site could not be read. */
    data class SiteFailed(val error: Throwable) : HeldSheet

    /** The source is no longer added, or no site file of the index built it. */
    data object SourceGone : HeldSheet

    /** The server did not take the sheet: for now, [waiting], the sheet then waiting on the device, or for good. */
    data class NotSent(val error: ApiResult.Error, val waiting: Boolean) : HeldSheet
}

/** The library seen from a browse of a site: the novels in it, adding one through the report of its sheet, removing. */
internal class BrowseShelfRepository(
    private val sources: SourceNovelRepository,
    private val firstUse: SheetFirstUseRepository,
    private val filing: ShelfFilingRepository,
    library: LibraryRepository,
    private val browse: LibraryBrowseRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** The time of the device, in milliseconds, against which the destinations read last age. */
    fun now() = clock()

    val undoWriter = ShelfUndoWriter(filing, library)

    suspend fun entry(id: Long) = filing.entry(id)

    suspend fun ids() = firstUse.shelving.memberIds()

    val shelfVersion: Long get() = filing.shelfVersion

    suspend fun choices() = firstUse.shelving.choices()

    suspend fun add(sheet: ReportedSheet, shelves: List<Long>) = firstUse.shelving.add(sheet, shelves)

    suspend fun remove(id: Long) = filing.entry(id).flatMap { book ->
        browse.remove(listOf(SelectedEntryRequest(book.membershipVersion, id))).flatMap {
            ApiResult.Success(ShelfUndo(book, null))
        }
    }

    /** Whether [id] is in the library, as the server says after a change made elsewhere; null when it cannot say. */
    suspend fun inLibrary(id: Long): Boolean? = when (val entry = filing.entry(id)) {
        is ApiResult.Success -> true
        is ApiResult.Error -> false.takeIf { entry.missingShelfEntry }
    }

    /** Reads [novel] and its chapters on its site, as its page would, and reports its sheet. */
    suspend fun report(page: SourcePage, novel: SNovel): HeldSheet {
        val source = sources.source(page.sourceId) ?: return HeldSheet.SourceGone
        val details = sources.details(source, novel)
        val chapters = sources.chapters(source, novel)
        val failure = details.exceptionOrNull() ?: chapters.exceptionOrNull()
        val read = details.getOrNull()?.copy(url = novel.url) ?: novel
        val sheet = sources.sheet(source, read, chapters.getOrDefault(emptyList()))

        return when {
            failure != null -> HeldSheet.SiteFailed(failure)
            sheet == null -> HeldSheet.SourceGone
            else -> firstUse.report(page.sourceId, sheet).held()
        }
    }
}

private fun SheetReport.held(): HeldSheet = when (this) {
    is SheetReport.Reported -> HeldSheet.Reported(sheet)
    is SheetReport.Waiting -> HeldSheet.NotSent(error, waiting = true)
    is SheetReport.Refused -> HeldSheet.NotSent(error, waiting = false)
}
