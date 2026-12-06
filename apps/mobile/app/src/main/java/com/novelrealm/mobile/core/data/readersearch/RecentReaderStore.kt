package com.novelrealm.mobile.core.data.readersearch

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.mobile.core.data.session.SessionStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val RECENT_LIMIT = 5

@Serializable
data class RecentReader(val id: Long, val pseudo: String, val avatarUrl: String?)

internal fun recentReaders(previous: List<RecentReader>, reader: RecentReader): List<RecentReader> =
    (listOf(reader) + previous.filterNot { it.id == reader.id }).take(RECENT_LIMIT)

/**
 * The profiles last opened from « Rechercher des lecteurs », newest first, per account and never sent to the server.
 * A session without a member ID keeps them in memory, as [com.novelrealm.mobile.core.data.catalog.RecentQueryStore].
 */
class RecentReaderStore internal constructor(private val preferences: SharedPreferences, private val memberId: Long?) {
    constructor(context: Context, session: SessionStore) : this(
        context.getSharedPreferences("reader-recents", Context.MODE_PRIVATE), session.userId(),
    )

    private var entries = emptyList<RecentReader>()

    fun read(): List<RecentReader> = memberId?.let { id ->
        preferences.getString(id.toString(), null)?.let { raw ->
            runCatching { Json.decodeFromString<List<RecentReader>>(raw) }.getOrNull()
        }
    } ?: entries

    fun remember(reader: RecentReader): List<RecentReader> = write(recentReaders(read(), reader))

    fun forget(id: Long): List<RecentReader> = write(read().filterNot { it.id == id })

    /** Empties the list and returns what it held, for an undo. */
    fun clear(): List<RecentReader> {
        val cleared = read()
        write(emptyList())

        return cleared
    }

    fun restore(readers: List<RecentReader>): List<RecentReader> = write(readers.take(RECENT_LIMIT))

    private fun write(readers: List<RecentReader>): List<RecentReader> {
        entries = readers
        memberId?.let { id -> preferences.edit { putString(id.toString(), Json.encodeToString(readers)) } }

        return readers
    }
}
