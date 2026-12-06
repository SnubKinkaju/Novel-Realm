package com.novelrealm.mobile.core.data.emoji

import org.junit.Assert.assertEquals
import org.junit.Test

private const val NOW = 1_000_000_000_000L
private const val DELTA = 1e-9

class FrecencyScoreTest {

    @Test
    fun aUseCountsHalfAfterOneHalfLife() {
        val entry = FrecencyEntry(score = 2.0, lastUsed = NOW - FrecencyScore.HALF_LIFE_MILLIS)

        assertEquals(1.0, FrecencyScore.decayed(entry, NOW), DELTA)
    }

    @Test
    fun recordingAddsOneToTheDecayedScore() {
        val entries = mapOf("🔥" to FrecencyEntry(score = 4.0, lastUsed = NOW - 2 * FrecencyScore.HALF_LIFE_MILLIS))

        val recorded = FrecencyScore.record(entries, "🔥", NOW)

        assertEquals(FrecencyEntry(score = 2.0, lastUsed = NOW), recorded["🔥"])
    }

    @Test
    fun aRecentEmojiOutranksOneUsedMoreLongAgo() {
        val entries = mapOf(
            "❤️" to FrecencyEntry(score = 3.0, lastUsed = NOW - 4 * FrecencyScore.HALF_LIFE_MILLIS),
            "🫡" to FrecencyEntry(score = 1.0, lastUsed = NOW),
        )

        assertEquals(listOf("🫡", "❤️"), FrecencyScore.rank(entries, NOW))
    }

    @Test
    fun keepsOnlyTheBestEntries() {
        val entries = (0 until FrecencyScore.MAX_ENTRIES).associate { "e$it" to FrecencyEntry(score = 2.0, NOW) }

        val recorded = FrecencyScore.record(entries, "new", NOW)

        assertEquals(FrecencyScore.MAX_ENTRIES, recorded.size)
        assertEquals(false, "new" in recorded)
    }

    @Test
    fun theServerScoreLiftsAnEmojiWithoutLoweringTheLocalOnes() {
        val entries = mapOf("😂" to FrecencyEntry(score = 5.0, lastUsed = NOW))

        val merged = FrecencyScore.merge(entries, mapOf("😂" to 2.0, "🫡" to 3.0), NOW)

        assertEquals(listOf("😂", "🫡"), FrecencyScore.rank(merged, NOW))
        assertEquals(5.0, merged.getValue("😂").score, DELTA)
    }
}
