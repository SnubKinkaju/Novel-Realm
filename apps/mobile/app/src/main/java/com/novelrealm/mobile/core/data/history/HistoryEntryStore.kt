package com.novelrealm.mobile.core.data.history

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HiddenReading(val accountId: Long, val chapterId: Long, val readAt: String)

internal interface HistoryVisibilityStore {
    suspend fun load(): Map<Long, String>

    suspend fun hide(id: Long, readAt: String): HiddenReading?

    suspend fun restore(reading: HiddenReading): Boolean
}

/** The API removes an entire novel. Dismissing one visit locally must include the account and reading time. */
internal class HistoryEntryStore(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val accountId: suspend () -> Long?,
) : HistoryVisibilityStore {
    override suspend fun load(): Map<Long, String> = withContext(dispatcher) {
        accountId()?.let(::preferences)?.all.orEmpty().mapNotNull { (key, value) ->
            key.toLongOrNull()?.let { id -> (value as? String)?.let { id to it } }
        }.toMap()
    }

    override suspend fun hide(id: Long, readAt: String): HiddenReading? = withContext(dispatcher) {
        val owner = accountId() ?: return@withContext null
        val prefs = preferences(owner)
        synchronized(prefs) { prefs.edit(commit = true) { putString(id.toString(), readAt) } }

        HiddenReading(owner, id, readAt)
    }

    override suspend fun restore(reading: HiddenReading): Boolean = withContext(dispatcher) {
        val prefs = preferences(reading.accountId)
        val key = reading.chapterId.toString()
        synchronized(prefs) {
            if (prefs.getString(key, null) == reading.readAt) prefs.edit(commit = true) { remove(key) }
        }

        true
    }

    private fun preferences(owner: Long) = context.getSharedPreferences("history.hidden.$owner", Context.MODE_PRIVATE)
}
