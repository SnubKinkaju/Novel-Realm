package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPlacementRequest
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.entry.flatMap
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.network.ApiResult

/**
 * The shelves a novel added to the library can go on: the member's default shelf [defaultId], or a choice among
 * [shelves] when the member asked to be asked.
 */
data class ShelfChoices(val shelves: List<ShelfRowResponse>, val defaultId: Long?, val ask: Boolean) {
    val needsPicker: Boolean get() = ask && shelves.isNotEmpty()
}

/**
 * Adds a novel read on a site to the library, as Mihon adds a manga from a browse: once its sheet is reported, with the
 * edition of that site, then on the shelves the member chose. The entry is added first, then filed, as the server's
 * filing of a new entry knows no edition.
 */
class SheetShelving(private val library: LibraryRepository, private val filing: ShelfFilingRepository) {

    /** The novels of the library, by the server's id. */
    suspend fun memberIds(): ApiResult<Set<Long>> = library.memberIds()

    suspend fun choices(): ApiResult<ShelfChoices> = filing.preference().flatMap { preference ->
        filing.summary().flatMap { summary ->
            val shelves = summary.categories
            val preferred = preference.categoryId.takeIf { preference.mode == ShelfDestinationType.CATEGORY }
            val named = shelves.firstOrNull { it.id == preferred }
            val ask = named == null && preference.mode != ShelfDestinationType.UNCATEGORIZED

            ApiResult.Success(ShelfChoices(shelves, named?.id, ask))
        }
    }

    /** Adds the novel of [sheet] with its edition, on [shelves]; none leaves it out of every shelf. */
    suspend fun add(sheet: ReportedSheet, shelves: List<Long>): ApiResult<Unit> =
        library.add(sheet.novelId, editionId = sheet.editionId).flatMap {
            if (shelves.isEmpty()) ApiResult.Success(Unit) else file(sheet.novelId, shelves)
        }

    private suspend fun file(novelId: Long, shelves: List<Long>): ApiResult<Unit> =
        filing.entry(novelId).flatMap { entry ->
            if (entry.categoryIds.toSet() == shelves.toSet()) return@flatMap ApiResult.Success(Unit)

            val placement = ShelfPlacementRequest(shelves.sorted(), emptyList())

            filing.replace(novelId, FilingRequest(entry.membershipVersion, placement = placement))
                .flatMap { ApiResult.Success(Unit) }
        }
}
