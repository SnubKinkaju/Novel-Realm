package com.novelrealm.mobile.feature.explore.migratenovels

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Mihon's novels of one source to migrate: those of the library followed through the site [siteKey]. */
@Serializable
data class MigrateNovelsRoute(val siteKey: String) : NavKey

/** Where the novels of a source lead: their page, and the choice of the target sources for those selected. */
data class MigrateNovelsNavigation(
    val onBack: () -> Unit,
    val onOpenNovel: (novelId: Long) -> Unit,
    val onContinue: (novelIds: List<Long>) -> Unit,
)
