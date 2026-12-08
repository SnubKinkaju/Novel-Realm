// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.core.network.withoutStatus
import com.novelrealm.mobile.feature.library.cache.LibraryTabPage
import com.novelrealm.mobile.feature.library.cache.keptFor
import com.novelrealm.mobile.feature.library.download.LibraryDownloadUiState
import com.novelrealm.mobile.feature.library.selection.LibraryUndo
import com.novelrealm.mobile.feature.library.tabs.tabKey
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import java.util.UUID

data class LibraryRangeAnchor(val scope: ShelfScopeType, val categoryId: Long?, val novelId: Long)

data class LibraryUiState(
    val criteria: LibraryCriteria = LibraryCriteria(),
    val summary: ShelfSummaryResponse? = null,
    val result: LibraryBrowseResponse? = null,
    val items: List<LibraryItemResponse> = emptyList(),
    val preference: ShelfPreferenceResponse? = null,
    val resumeTargets: Map<Long, ResumeChapter> = emptyMap(),
    val display: LibraryDisplay = LibraryDisplay(),
    val selection: Set<Long> = emptySet(),
    val rangeAnchor: LibraryRangeAnchor? = null,
    val filingShelfId: Long? = null,
    val busy: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val overviewError: String? = null,
    val error: String? = null,
    val offline: Boolean = false,
    val overviewOffline: Boolean = false,
    val pageError: String? = null,
    val refreshing: Boolean = false,
    val lastSyncMillis: Long? = null,
    val writingShelf: Boolean = false,
    val shelfError: String? = null,
    val notices: List<LibraryNotice> = emptyList(),
    val downloads: LibraryDownloadUiState = LibraryDownloadUiState(),
    val tabPages: Map<String, LibraryTabPage> = emptyMap(),
) {
    val message: String? get() = notices.firstOrNull()?.text
    val filtered: Boolean get() = criteria.query.isNotBlank() || criteria.status != null || criteria.unread ||
        criteria.excludeUnread
    val selecting: Boolean get() = selection.isNotEmpty() || filingShelfId != null
    val canLoadMore: Boolean
        get() = !loading && !loadingMore && result.let { it != null && criteria.page + 1 < it.items.totalPages }

    /** The loaded novels the grid shows, those the « Téléchargés » filter accepts: every selection reads them. */
    val visibleItems: List<LibraryItemResponse> by lazy { downloads.shown(items) }

    val selectedItems: List<LibraryItemResponse> get() = visibleItems.filter { it.novel.id in selection }
}

data class LibraryNotice(val id: String, val text: String, val undo: List<LibraryUndo> = emptyList(),
    val retry: Boolean = false)

/** The library with its downloads: a novel the « Téléchargés » filter now hides leaves the selection. */
internal fun LibraryUiState.withDownloads(downloads: LibraryDownloadUiState): LibraryUiState =
    copy(downloads = downloads).keepingVisibleSelection()

/** The state with its selection and its range anchor kept to the novels the grid shows. */
internal fun LibraryUiState.keepingVisibleSelection(): LibraryUiState {
    val visible = visibleItems.mapTo(HashSet()) { it.novel.id }

    return copy(selection = selection.filterTo(LinkedHashSet()) { it in visible },
        rangeAnchor = rangeAnchor?.takeIf { it.novelId in visible })
}

/** The shelves and the addition preference just asked, each kept from before when its request failed. */
internal fun LibraryUiState.withOverview(shelves: ApiResult<ShelfSummaryResponse>,
    preference: ApiResult<ShelfPreferenceResponse>): LibraryUiState {
    val failure = listOf(shelves, preference).filterIsInstance<ApiResult.Error>().firstOrNull()

    return copy(
        summary = shelves.dataOrNull() ?: summary,
        preference = preference.dataOrNull() ?: this.preference,
        overviewError = failure?.libraryMessage(),
        overviewOffline = failure?.isConnectionFailure == true,
    )
}

internal fun LibraryUiState.withResumeTarget(id: Long, target: ResumeChapter?) =
    copy(resumeTargets = if (target == null) resumeTargets - id else resumeTargets + (id to target))

internal fun LibraryUiState.withNotice(text: String, undo: List<LibraryUndo> = emptyList(),
    retry: Boolean = false): LibraryUiState =
    copy(notices = notices + LibraryNotice(UUID.randomUUID().toString(), text, undo, retry))

internal fun ApiResult.Error.libraryMessage(): String = when (code) {
    null -> withoutStatus("Vérifiez votre connexion et réessayez.")
    HTTP_UNAUTHORIZED -> "Votre session a expiré. Reconnectez-vous."
    else -> userMessage()
}

internal fun LibraryUiState.select(novelId: Long, range: Boolean = false): LibraryUiState {
    val anchor = LibraryRangeAnchor(criteria.scope, criteria.categoryId, novelId)
    val selected = when {
        range -> rangeTo(novelId)
        novelId in selection -> selection - novelId
        else -> selection + novelId
    }

    return copy(selection = selected, rangeAnchor = anchor.takeIf { novelId in selected })
}

private fun LibraryUiState.rangeTo(novelId: Long): Set<Long> {
    val ids = visibleItems.map { it.novel.id }
    val anchor = rangeAnchor?.takeIf {
        it.scope == criteria.scope && it.categoryId == criteria.categoryId && it.novelId in selection
    }

    val start = ids.indexOf(anchor?.novelId)
    val end = ids.indexOf(novelId)

    if (start < 0 || end < 0) return selection + novelId

    return selection + ids.subList(minOf(start, end), maxOf(start, end) + 1)
}

internal fun LibraryUiState.allSelected(): Set<Long> = visibleItems.mapTo(linkedSetOf()) { it.novel.id }

internal fun LibraryUiState.inverted(): Set<Long> = visibleItems.asSequence().map { it.novel.id }
    .filterNot { it in selection }.toCollection(linkedSetOf())

/**
 * The state while [first] loads. A tab opened again starts from what it last showed; a change of filter or sort on the
 * open tab forgets every kept tab, which answered the old one.
 */
internal fun LibraryUiState.loadingCriteria(first: LibraryCriteria, same: Boolean): LibraryUiState {
    val kept = if (same) null else tabPages.keptFor(first)
    val refiltered = !same && first.tabKey == criteria.tabKey

    return copy(
        criteria = first,
        loading = true,
        loadingMore = false,
        pageError = null,
        error = null,
        offline = false,
        items = if (same) items else kept?.items.orEmpty(),
        result = if (same) result else kept?.result,
        rangeAnchor = rangeAnchor.takeIf { same },
        selection = if (same) selection else emptySet(),
        tabPages = if (refiltered) emptyMap() else tabPages,
    )
}
