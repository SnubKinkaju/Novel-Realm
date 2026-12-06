package com.novelrealm.mobile.feature.explore.shelving

import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPlacementRequest
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.entry.flatMap
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.membership.ShelfUndo
import com.novelrealm.mobile.core.data.membership.ShelfUndoWriter
import com.novelrealm.mobile.core.network.ApiResult

internal data class ShelfChoices(val shelves: List<ShelfRowResponse>, val defaultId: Long?, val ask: Boolean) {
    val needsPicker get() = ask && shelves.isNotEmpty()
}

internal class BrowseShelfRepository(
    private val filing: ShelfFilingRepository,
    private val library: LibraryRepository,
    private val browse: LibraryBrowseRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** The time of the device, in milliseconds, against which the destinations read last age. */
    fun now() = clock()

    val undoWriter = ShelfUndoWriter(filing, library)

    suspend fun entry(id: Long) = filing.entry(id)

    suspend fun ids() = library.memberIds()

    val shelfVersion: Long get() = filing.shelfVersion

    suspend fun choices() = filing.preference().flatMap { preference ->
        filing.summary().flatMap { summary ->
            val shelves = summary.categories
            val preferred = preference.categoryId.takeIf { preference.mode == ShelfDestinationType.CATEGORY }
            val named = shelves.firstOrNull { it.id == preferred }
            ApiResult.Success(ShelfChoices(shelves, named?.id, named == null &&
                preference.mode != ShelfDestinationType.UNCATEGORIZED))
        }
    }

    suspend fun add(id: Long, shelves: List<Long>) =
        filing.add(id, FilingRequest(placement = ShelfPlacementRequest(shelves, emptyList())))

    suspend fun remove(id: Long) = filing.entry(id).flatMap { book ->
        browse.remove(listOf(SelectedEntryRequest(book.membershipVersion, id))).flatMap {
            ApiResult.Success(ShelfUndo(book, null))
        }
    }
}
