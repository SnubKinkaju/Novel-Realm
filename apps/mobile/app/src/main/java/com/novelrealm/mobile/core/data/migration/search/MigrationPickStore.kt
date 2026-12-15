package com.novelrealm.mobile.core.data.migration.search

import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The novel of the source [sourceId] the member picked by hand for the novel [novelId] of a migration list. */
data class MigrationPick(val novelId: Long, val sourceId: Long, val novel: SNovel)

/**
 * Mihon's result of the manual search: the search screen leaves the pick here and closes, and the migration list
 * under it takes it for the novel it names.
 */
class MigrationPickStore {
    private val state = MutableStateFlow<MigrationPick?>(null)

    val pick: StateFlow<MigrationPick?> = state.asStateFlow()

    fun leave(pick: MigrationPick) {
        state.value = pick
    }

    fun take(pick: MigrationPick) {
        state.compareAndSet(pick, null)
    }
}
