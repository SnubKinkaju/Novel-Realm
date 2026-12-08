package com.novelrealm.mobile.feature.novel.library

import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ShelfPlacementRequest
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.feature.novel.detail.pageMessage
import com.novelrealm.mobile.core.data.membership.ShelfUndo
import java.net.HttpURLConnection.HTTP_NOT_FOUND

data class NovelLibraryUiState(
    val novelId: Long,
    val entry: LibraryItemResponse? = null,
    val summary: ShelfSummaryResponse? = null,
    val picker: Boolean = false,
    val busy: Boolean = false,
    val notice: String? = null,
    val undo: ShelfUndo? = null,
    val error: String? = null,
    val loaded: Boolean = false,
) {
    val status get() = entry?.status?.value
    val inLibrary get() = entry != null
    val shelvedIds get() = entry?.categoryIds.orEmpty().toSet()
    val categories get() = summary?.categories.orEmpty()
}

internal fun NovelLibraryUiState.matchesPlacement(expected: ShelfPlacementRequest?): Boolean {
    if (expected == null) return true

    val existing = categories.associate { it.name to it.id }
    val resolvedNames = expected.newCategoryNames.mapNotNull(existing::get)

    return resolvedNames.size == expected.newCategoryNames.size &&
        shelvedIds == (expected.categoryIds + resolvedNames).toSet()
}

internal fun NovelLibraryUiState.withLibraryResults(
    shelves: ApiResult<ShelfSummaryResponse>,
    membership: ApiResult<LibraryItemResponse>,
): NovelLibraryUiState {
    val membershipError = membership as? ApiResult.Error
    val failure = (shelves as? ApiResult.Error) ?: membershipError?.takeUnless { it.code == HTTP_NOT_FOUND }
    val member = if (membershipError?.code == HTTP_NOT_FOUND) null else membership.dataOrNull() ?: entry

    return copy(summary = shelves.dataOrNull() ?: summary, entry = member, error = failure?.pageMessage(),
        loaded = true)
}

internal fun NovelLibraryUiState.openPicker(found: Boolean): NovelLibraryUiState =
    if (found) copy(picker = true)
    else copy(picker = false, error = error ?: "Ce roman n’est plus dans votre bibliothèque.")

internal fun NovelLibraryUiState.withPlacement(
    item: LibraryItemResponse,
    shelves: ShelfSummaryResponse?,
): NovelLibraryUiState = copy(entry = item, summary = shelves ?: summary, error = null)

internal fun NovelLibraryUiState.afterFiling(previous: NovelLibraryUiState): NovelLibraryUiState {
    if (error != null || entry == previous.entry) return this

    val removed = previous.shelvedIds - shelvedIds
    val shelfName = previous.categories.firstOrNull { it.id == removed.singleOrNull() }?.name
    val message = when {
        !inLibrary || removed.isEmpty() -> null
        shelfName != null -> "Retiré de « $shelfName »"
        else -> "Roman retiré de " + if (removed.size == 1) "l’étagère" else "${removed.size} étagères"
    }

    return copy(picker = false,
        notice = message, undo = previous.entry?.takeIf { !inLibrary || message != null }?.let { ShelfUndo(it, entry) })
}
