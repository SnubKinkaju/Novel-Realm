package com.novelrealm.mobile.feature.explore.migratenovels

sealed interface MigrateNovelsAction {

    data class ToggleSelection(val novelId: Long) : MigrateNovelsAction

    data object ClearSelection : MigrateNovelsAction

    /** The library is read again: back from a migration, which moved novels off the source, or a retry. */
    data object Reload : MigrateNovelsAction
}
