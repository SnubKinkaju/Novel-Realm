package com.novelrealm.mobile.core.data.offline

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private const val FILE_NAME = "pending-progress"
private const val KEY_PENDING = "pending"

/** The reading progress made with no network, by chapter: what the server must still hear, once. */
@Serializable
data class PendingProgress(
    val chapterId: Long,
    val opened: Boolean = false,
    val finished: Boolean = false,
    /** The last position saved, from 0 to 100; null when only an opening or a finish waits. */
    val percent: Int? = null,
)

/**
 * The reading progress the server could not receive, kept on the device until the network is back. A chapter keeps
 * one entry: a later position replaces an earlier one, and a finish outlives the positions that follow it.
 */
class PendingProgressStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow(read())

    val pending: StateFlow<List<PendingProgress>> = state.asStateFlow()

    fun opened(chapterId: Long) = change(chapterId) { it.copy(opened = true) }

    fun finished(chapterId: Long) = change(chapterId) { it.copy(finished = true, percent = null) }

    fun positioned(chapterId: Long, percent: Int) = change(chapterId) { it.copy(percent = percent) }

    /** What [sent] carried reached the server; what came for the chapter since stays. */
    @Synchronized
    fun delivered(sent: PendingProgress) = save(state.value.mapNotNull { entry ->
        if (entry.chapterId != sent.chapterId) return@mapNotNull entry

        entry.copy(
            opened = entry.opened && !sent.opened,
            finished = entry.finished && !sent.finished,
            percent = entry.percent.takeUnless { it == sent.percent },
        ).takeIf { it.opened || it.finished || it.percent != null }
    })

    /** A position the server took directly makes an older one waiting here obsolete. */
    @Synchronized
    fun positionSent(chapterId: Long) = save(state.value.mapNotNull { entry ->
        if (entry.chapterId != chapterId) entry else entry.copy(percent = null).takeIf { it.opened || it.finished }
    })

    @Synchronized
    private fun change(chapterId: Long, update: (PendingProgress) -> PendingProgress) {
        val current = state.value.firstOrNull { it.chapterId == chapterId } ?: PendingProgress(chapterId)
        val changed = update(current).let { if (it.finished) it.copy(percent = null) else it }

        save(state.value.filterNot { it.chapterId == chapterId } + changed)
    }

    private fun save(entries: List<PendingProgress>) {
        state.value = entries
        storage.edit { putString(KEY_PENDING, json.encodeToString(listSerializer, entries)) }
    }

    private fun read(): List<PendingProgress> = try {
        storage.getString(KEY_PENDING, null)?.let { json.decodeFromString(listSerializer, it) }.orEmpty()
    } catch (_: SerializationException) {
        emptyList()
    }

    private companion object {
        val listSerializer = ListSerializer(PendingProgress.serializer())
    }
}
