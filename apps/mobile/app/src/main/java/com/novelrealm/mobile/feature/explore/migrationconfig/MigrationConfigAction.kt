package com.novelrealm.mobile.feature.explore.migrationconfig

import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.migration.settings.MigrationSearchSettings

sealed interface MigrationConfigAction {

    data class ToggleSource(val sourceId: Long) : MigrationConfigAction

    /** Mihon's « Select all », « Select none », « Select enabled sources » and « Select pinned sources ». */
    data class Select(val selection: SourceSelection) : MigrationConfigAction

    /** A selected source dragged from the place [from] to the place [to] among the selected sources. */
    data class Reorder(val from: Int, val to: Int) : MigrationConfigAction

    /** The selected sources are saved, as the member goes on with them. */
    data object SaveSources : MigrationConfigAction

    data class ToggleFlag(val flag: MigrationFlag) : MigrationConfigAction

    data class ChangeSearch(val settings: MigrationSearchSettings) : MigrationConfigAction
}
