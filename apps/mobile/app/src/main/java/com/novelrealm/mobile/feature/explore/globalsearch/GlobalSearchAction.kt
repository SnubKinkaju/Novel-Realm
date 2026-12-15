package com.novelrealm.mobile.feature.explore.globalsearch

sealed interface GlobalSearchAction {

    data class ChangeQuery(val query: String) : GlobalSearchAction

    data object Search : GlobalSearchAction

    /** Mihon's source filter: only the pinned sources, or every source. */
    data class SetPinnedOnly(val pinnedOnly: Boolean) : GlobalSearchAction

    data object ToggleHasResults : GlobalSearchAction
}
