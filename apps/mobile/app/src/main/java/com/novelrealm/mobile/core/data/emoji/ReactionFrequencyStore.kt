package com.novelrealm.mobile.core.data.emoji

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val FILE_NAME = "reaction_frequency"
private const val KEY_FREQUENCY = "frequency"

/**
 * What the device knows of the reader's emoji: how much each is used, the skin tone chosen for each emoji that has
 * them, and when the ranking of the server was last merged.
 */
@Serializable
data class ReactionFrequency(
    val entries: Map<String, FrecencyEntry> = emptyMap(),
    val tones: Map<String, String> = emptyMap(),
    val syncedAt: Long = 0L,
)

/** The reader's emoji habits, kept on the device so that the quick bar is personal from the first reaction. */
class ReactionFrequencyStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val json = Json { ignoreUnknownKeys = true }

    private val mutableFrequency = MutableStateFlow(read())
    val frequency: StateFlow<ReactionFrequency> = mutableFrequency.asStateFlow()

    fun update(transform: (ReactionFrequency) -> ReactionFrequency) {
        mutableFrequency.update(transform)
        storage.edit { putString(KEY_FREQUENCY, json.encodeToString(ReactionFrequency.serializer(), frequency.value)) }
    }

    // A value unreadable after a change of format starts a new history rather than break the reactions.
    private fun read(): ReactionFrequency {
        val stored = storage.getString(KEY_FREQUENCY, null) ?: return ReactionFrequency()

        return runCatching { json.decodeFromString(ReactionFrequency.serializer(), stored) }
            .getOrDefault(ReactionFrequency())
    }
}
