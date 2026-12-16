package com.novelrealm.mobile.feature.explore.migratesearch

import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchAction

sealed interface MigrateSearchAction {

    /** An action of the bar of the global search: the query, the search, the sources with results only. */
    data class Search(val action: GlobalSearchAction) : MigrateSearchAction

    data class Pick(val novel: Novel) : MigrateSearchAction

    data class ToggleFlag(val flag: MigrationFlag) : MigrateSearchAction

    data class Migrate(val copy: Boolean) : MigrateSearchAction

    data object DismissDialog : MigrateSearchAction
}
