package com.novelrealm.mobile.feature.explore.migrationdialogs

import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag

/** Mihon's confirmation of a migration or a copy of the [total] novels of the list, [skipped] of them unmatched. */
internal data class MigrateAllPrompt(val copy: Boolean, val total: Int, val skipped: Int)

/** What the dialog shows: the flags chosen, whether the move runs, and why the last one failed. */
internal data class MigrateNovelPrompt(val flags: Set<MigrationFlag>, val migrating: Boolean, val error: String?)

/** What the dialog does: a flag toggled, the new novel shown, the move as a migration or a copy, the dialog closed. */
internal data class MigrateNovelEvents(
    val onToggle: (MigrationFlag) -> Unit,
    val onShow: () -> Unit,
    val onMigrate: (copy: Boolean) -> Unit,
    val onDismiss: () -> Unit,
)
