package com.novelrealm.mobile.feature.explore.migratesources

sealed interface MigrateSourcesAction {

    /** The library is read again, as the tab comes back into view or the member retries after an error. */
    data object Refresh : MigrateSourcesAction

    data object ToggleSortMode : MigrateSourcesAction

    data object ToggleSortDirection : MigrateSourcesAction
}
