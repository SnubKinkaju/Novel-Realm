package com.novelrealm.mobile.core.data.catalog

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.mobile.core.data.session.SessionStore
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val RECENT_LIMIT = 8

internal fun recentQueries(previous: List<String>, value: String): List<String> {
    val term = value.trim()

    return if (term.isEmpty()) previous else
        (listOf(term) + previous.filterNot { it.equals(term, ignoreCase = true) }).take(RECENT_LIMIT)
}

/** Older sessions lack a member ID. Keep their searches in memory until sign-in can identify the owner. */
class RecentQueryStore internal constructor(private val preferences: SharedPreferences, private val memberId: Long?) {
    constructor(context: Context, session: SessionStore) : this(
        context.getSharedPreferences("catalogue-queries", Context.MODE_PRIVATE), session.userId(),
    )

    private var entries = emptyList<String>()

    fun read(): List<String> = memberId?.let { id ->
        preferences.getString(id.toString(), null)?.let { raw ->
            runCatching { Json.decodeFromString<List<String>>(raw) }.getOrNull()
        }
    } ?: entries

    fun remember(query: String): List<String> {
        entries = recentQueries(read(), query)
        memberId?.let { id -> preferences.edit { putString(id.toString(), Json.encodeToString(entries)) } }

        return entries
    }
}
