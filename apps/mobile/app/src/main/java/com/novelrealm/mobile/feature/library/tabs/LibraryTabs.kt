// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.tabs

import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R

internal fun libraryTabs(summary: ShelfSummaryResponse?): List<LibraryTab> = buildList {
    if (summary == null || summary.categories.isEmpty() || summary.allCount == 0L) {
        add(LibraryTab(null, ShelfScopeType.ALL, UiText.Resource(R.string.library_default_shelf_label),
            summary?.allCount ?: 0))

        return@buildList
    }

    if (summary.uncategorizedCount > 0) {
        add(LibraryTab(null, ShelfScopeType.UNCATEGORIZED, UiText.Resource(R.string.library_default_shelf_label),
            summary.uncategorizedCount))
    }

    summary.categories.forEach { add(LibraryTab(it.id, ShelfScopeType.CATEGORY, UiText.Raw(it.name), it.count)) }
}

/** Mihon hides the row when its only tab is the default one, which no shelf of the reader names. */
internal fun showsTabRow(tabs: List<LibraryTab>, enabled: Boolean): Boolean =
    enabled && tabs.isNotEmpty() && (tabs.size > 1 || tabs.first().id != null)

internal fun tabKey(scope: ShelfScopeType, categoryId: Long?): String = categoryId?.toString() ?: scope.value

internal val LibraryCriteria.tabKey: String get() = tabKey(scope, categoryId)

/** The first tab, when [summary] no longer holds the tab of [criteria]; null while it does. */
internal fun missingTabTarget(criteria: LibraryCriteria, summary: ShelfSummaryResponse): LibraryCriteria? {
    val tabs = libraryTabs(summary)

    if (tabs.any { it.matches(criteria) }) return null

    return criteria.copy(scope = tabs.first().scope, categoryId = tabs.first().id)
}

internal fun emptyTabMessage(criteria: LibraryCriteria): UiText = when {
    criteria.query.isNotBlank() -> UiText.Resource(R.string.common_no_results_empty)
    criteria.status != null || criteria.unread || criteria.excludeUnread ->
        UiText.Resource(R.string.library_no_matches_empty)
    criteria.scope == ShelfScopeType.ALL -> UiText.Resource(R.string.library_empty)
    else -> UiText.Resource(R.string.library_shelf_empty)
}

internal data class LibraryTab(val id: Long?, val scope: ShelfScopeType, val label: UiText, val count: Long) {
    val key: String get() = tabKey(scope, id)

    fun matches(criteria: LibraryCriteria): Boolean = scope == criteria.scope && id == criteria.categoryId
}
