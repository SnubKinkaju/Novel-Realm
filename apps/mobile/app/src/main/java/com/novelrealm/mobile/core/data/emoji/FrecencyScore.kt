package com.novelrealm.mobile.core.data.emoji

import kotlin.math.pow
import kotlinx.serialization.Serializable

/** The score of an emoji when it was last used: decayed to now, it says how much the reader uses it. */
@Serializable
data class FrecencyEntry(val score: Double, val lastUsed: Long)

/**
 * Frecency, as Discord and Slack rank emoji: each use counts 1 and halves every two weeks, so an emoji used a lot long
 * ago gives way to one used a little lately. The score is kept decayed to its last use, so that a use costs one
 * update and a ranking one decay per emoji. The API ranks with the same half-life.
 */
object FrecencyScore {

    const val HALF_LIFE_MILLIS: Long = 14L * 24 * 60 * 60 * 1000

    /** The entries kept on the device; an emoji below them weighs too little to reach the quick bar again. */
    const val MAX_ENTRIES = 64

    private const val HALF = 0.5

    fun decayed(entry: FrecencyEntry, now: Long): Double {
        val age = (now - entry.lastUsed).coerceAtLeast(0L)

        return entry.score * HALF.pow(age.toDouble() / HALF_LIFE_MILLIS)
    }

    fun record(entries: Map<String, FrecencyEntry>, emoji: String, now: Long): Map<String, FrecencyEntry> {
        val previous = entries[emoji]?.let { decayed(it, now) } ?: 0.0

        return capped(entries + (emoji to FrecencyEntry(previous + 1, now)), now)
    }

    /** The emoji, most used first. */
    fun rank(entries: Map<String, FrecencyEntry>, now: Long): List<String> =
        entries.entries.sortedByDescending { decayed(it.value, now) }.map { it.key }

    /**
     * Joins the ranking of the server, already decayed to now, with the one of the device: per emoji the higher score
     * wins, so a reaction made on another phone lifts an emoji without erasing what this phone knows.
     */
    fun merge(entries: Map<String, FrecencyEntry>, remote: Map<String, Double>, now: Long): Map<String, FrecencyEntry> {
        val merged = entries.toMutableMap()

        remote.forEach { (emoji, score) ->
            val local = entries[emoji]?.let { decayed(it, now) } ?: 0.0

            if (score > local) merged[emoji] = FrecencyEntry(score, now)
        }

        return capped(merged, now)
    }

    private fun capped(entries: Map<String, FrecencyEntry>, now: Long): Map<String, FrecencyEntry> =
        if (entries.size <= MAX_ENTRIES) entries
        else rank(entries, now).take(MAX_ENTRIES).associateWith { entries.getValue(it) }
}
