package com.novelrealm.mobile.feature.explore.migrationconfig

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Mihon's choice of the target sources for the novels [novelIds] of the library, their ids joined by commas. */
@Serializable
data class MigrationConfigRoute(val novelIds: String) : NavKey {
    constructor(novelIds: List<Long>) : this(novelIds.joinToString(","))
}

/** The novels of a route, in its order. */
internal fun MigrationConfigRoute.ids(): List<Long> = novelIds.split(",").mapNotNull(String::toLongOrNull)

/**
 * Where the choice of the sources leads, in place of itself: the manual search of one novel, or the migration list of
 * several with the words added to every search.
 */
data class MigrationConfigNavigation(
    val onBack: () -> Unit,
    val onSearch: (novelId: Long) -> Unit,
    val onStart: (novelIds: List<Long>, extraQuery: String) -> Unit,
)
