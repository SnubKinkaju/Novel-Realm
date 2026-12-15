package com.novelrealm.mobile.feature.explore.catalog

import androidx.annotation.StringRes
import com.novelrealm.mobile.R

/** The tabs of Explorer, Mihon's Browse, in the order of their pages. */
internal enum class ExploreTab(@param:StringRes val label: Int) {
    Sources(R.string.explore_sources_tab_label),
    Extensions(R.string.explore_extensions_tab_label),
    Migrate(R.string.explore_migrate_tab_label),
}
