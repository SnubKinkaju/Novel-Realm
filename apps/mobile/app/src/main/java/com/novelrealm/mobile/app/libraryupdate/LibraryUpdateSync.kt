package com.novelrealm.mobile.app.libraryupdate

import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettings
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.data.session.SessionScoped
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the server told whether the member updates their library automatically, `users.auto_library_update`, which it
 * reads to push them the new chapters other members find. The device decides: once the member chose an interval here,
 * each change of it is [write]n. A device that never chose takes the choice the server keeps, [read] (null when it
 * cannot be read), daily when it is on.
 */
class LibraryUpdateSync(
    private val scope: CoroutineScope,
    private val store: LibraryUpdateSettingsStore,
    private val read: suspend () -> Boolean?,
    private val write: suspend (Boolean) -> Unit,
) : SessionScoped {

    private var observation: Job? = null

    @Synchronized
    override fun onSessionStarted(account: AccountKey) {
        observation?.cancel()
        observation = scope.launch {
            if (!store.settings.value.chosen && read() == true) store.update(::adopted)

            store.settings.filter { it.chosen }.map { it.automatic }.distinctUntilChanged().collect { write(it) }
        }
    }

    @Synchronized
    override fun onSessionEnded() {
        observation?.cancel()
        observation = null
    }

    private fun adopted(settings: LibraryUpdateSettings) =
        if (settings.chosen) settings else settings.copy(intervalHours = LibraryUpdateSettings.DAILY, chosen = true)
}
