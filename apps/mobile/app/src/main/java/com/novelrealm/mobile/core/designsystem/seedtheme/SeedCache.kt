package com.novelrealm.mobile.core.designsystem.seedtheme

private const val LOAD_FACTOR = 0.75f

/** What a picture gave: its seed, or null when it was too grey to have one. */
data class SampledSeed(val color: Int?)

/**
 * The seeds already drawn from pictures, by address, for the [capacity] pictures last asked for: a picture is sampled
 * once, however often a page recomposes or comes back. A failed sampling is not kept, so the next visit tries again.
 */
class SeedCache(capacity: Int) {
    private val seeds = object : LinkedHashMap<String, SampledSeed>(capacity, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SampledSeed>?) = size > capacity
    }

    fun peek(key: String): SampledSeed? = synchronized(seeds) { seeds[key] }

    fun put(key: String, seed: SampledSeed) {
        synchronized(seeds) { seeds[key] = seed }
    }

    suspend fun get(key: String, sample: suspend () -> Result<Int?>): SampledSeed? {
        peek(key)?.let { return it }

        return sample().map(::SampledSeed).getOrNull()?.also { sampled -> synchronized(seeds) { seeds[key] = sampled } }
    }
}
