package com.novelrealm.mobile.core.data.libraryupdate.run

import com.novelrealm.mobile.core.data.libraryupdate.work.StartLibraryUpdate
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The library update as the shell sees it: a start the member asks for, and the new chapters not seen yet. */
class LibraryUpdateRepository(private val starter: StartLibraryUpdate, preferences: LibraryPreferences) {

    /** Mihon's badge of the Updates tab: the new chapters not seen yet, or none when the setting hides the count. */
    val unseen: Flow<Long> =
        combine(preferences.newShowUpdatesCount.changes(), preferences.newUpdatesCount.changes()) { show, count ->
            if (show) count.toLong() else 0L
        }

    /** Starts an update of [categoryId], or of the whole library for null; false when one already runs. */
    suspend fun start(categoryId: Long?): Boolean = starter.await(categoryId)
}
