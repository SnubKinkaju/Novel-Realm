package com.novelrealm.mobile.core.data.libraryupdate.run

import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/** The badge of the Recents tab follows the unseen chapters of the active profile. */
class LibraryUpdateRepository(preferences: LibraryPreferences) {

    /** Mihon's badge of the Updates tab: the new chapters not seen yet, or none when the setting hides the count. */
    val unseen: Flow<Long> =
        combine(preferences.newShowUpdatesCount.changes(), preferences.newUpdatesCount.changes()) { show, count ->
            if (show) count.toLong() else 0L
        }
}

/** Recents can open the last completed manual check until the next run or profile change. */
class ManualUpdateStore {
    private val latest = MutableStateFlow<ManualUpdate?>(null)
    val report = latest.asStateFlow()

    internal fun record(event: ManualUpdate) {
        latest.value = when {
            event.queued == 0 -> event.copy(summary = ManualUpdateSummary(0, 0, 0))
            else -> event.takeIf { it.summary != null }
        }
    }

    internal fun clear() {
        latest.value = null
    }
}
