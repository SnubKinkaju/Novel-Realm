package com.novelrealm.mobile.core.data.catalog

/** The last [capacity] entries put or read, the least recent one dropped first. */
internal class RecentEntries<K, V>(capacity: Int) {

    private val entries = object : LinkedHashMap<K, V>(capacity, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > capacity
    }

    operator fun get(key: K): V? = synchronized(entries) { entries[key] }

    fun put(key: K, value: V) {
        synchronized(entries) { entries[key] = value }
    }

    fun clear() {
        synchronized(entries) { entries.clear() }
    }

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}
