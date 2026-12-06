package com.novelrealm.mobile.core.data.history

import android.content.Context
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
        synchronized(prefs) {
            HiddenReading(owner, id, readAt).takeIf { prefs.edit().putString(id.toString(), readAt).commit() }
        }
    }

    override suspend fun restore(reading: HiddenReading): Boolean = withContext(dispatcher) {
        val prefs = preferences(reading.accountId)
        val key = reading.chapterId.toString()
        synchronized(prefs) {
            prefs.getString(key, null) != reading.readAt || prefs.edit().remove(key).commit()
        }
    }

    private fun preferences(owner: Long) = context.getSharedPreferences("history.hidden.$owner", Context.MODE_PRIVATE)
}
