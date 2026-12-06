// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.download

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val FILE_NAME = "download-settings"
private const val KEY_WIFI_ONLY = "wifi-only"
private const val KEY_DELETE_READ = "delete-after-read"
private const val KEY_NEW_CHAPTERS = "download-new-chapters"
private const val KEY_DOWNLOADED_ONLY = "downloaded-only"
private const val KEY_LIBRARY_FILTER = "library-downloaded-filter"

/** The library's « Téléchargés » filter: every novel, only the downloaded ones, or none of them. */
enum class DownloadedFilter { ANY, INCLUDE, EXCLUDE }

/** Mihon's download preferences that make sense for text, with its defaults, and its « Downloaded only » mode. */
data class DownloadSettings(
    val wifiOnly: Boolean = true,
    val deleteAfterRead: Boolean = false,
    val downloadNewChapters: Boolean = false,
    val downloadedOnly: Boolean = false,
    val libraryFilter: DownloadedFilter = DownloadedFilter.ANY,
)

class DownloadSettingsStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val state = MutableStateFlow(read())

    val settings: StateFlow<DownloadSettings> = state.asStateFlow()

    fun update(transform: (DownloadSettings) -> DownloadSettings) {
        val next = transform(state.value)

        storage.edit {
            putBoolean(KEY_WIFI_ONLY, next.wifiOnly)
            putBoolean(KEY_DELETE_READ, next.deleteAfterRead)
            putBoolean(KEY_NEW_CHAPTERS, next.downloadNewChapters)
            putBoolean(KEY_DOWNLOADED_ONLY, next.downloadedOnly)
            putString(KEY_LIBRARY_FILTER, next.libraryFilter.name)
        }

        state.value = next
    }

    private fun read(): DownloadSettings {
        val defaults = DownloadSettings()

        return DownloadSettings(
            wifiOnly = storage.getBoolean(KEY_WIFI_ONLY, defaults.wifiOnly),
            deleteAfterRead = storage.getBoolean(KEY_DELETE_READ, defaults.deleteAfterRead),
            downloadNewChapters = storage.getBoolean(KEY_NEW_CHAPTERS, defaults.downloadNewChapters),
            downloadedOnly = storage.getBoolean(KEY_DOWNLOADED_ONLY, defaults.downloadedOnly),
            libraryFilter = DownloadedFilter.entries.firstOrNull { it.name == storage.getString(KEY_LIBRARY_FILTER,
                null) } ?: defaults.libraryFilter,
        )
    }
}
