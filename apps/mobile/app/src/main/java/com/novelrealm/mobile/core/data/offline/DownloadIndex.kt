// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.offline

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The chapters on the device by novel, kept in memory as Mihon's DownloadCache: whether a chapter is downloaded, and
 * how many chapters of a novel are, answer at once, without reading the disk. [load] reads the folders once; every
 * download and deletion then updates it.
 */
class DownloadIndex(private val scan: () -> Map<Long, Set<Long>>) {

    private val state = MutableStateFlow<Map<Long, Set<Long>>>(emptyMap())
    private var loaded = false

    /** The ids of the downloaded chapters, by novel; a novel with none is absent. */
    val chapters: StateFlow<Map<Long, Set<Long>>> = state.asStateFlow()

    @Synchronized
    fun load() {
        if (loaded) return

        val found = scan()
        loaded = true
        state.update { current -> found + current.filterKeys { it !in found } }
    }

    fun isDownloaded(chapterId: Long): Boolean = state.value.values.any { chapterId in it }

    fun count(novelId: Long): Int = state.value[novelId]?.size ?: 0

    fun novelOf(chapterId: Long): Long? = state.value.entries.firstOrNull { chapterId in it.value }?.key

    fun added(novelId: Long, chapterId: Long) = state.update { it + (novelId to (it[novelId].orEmpty() + chapterId)) }

    fun removed(novelId: Long, chapterIds: Collection<Long>) = state.update { index ->
        val left = index[novelId].orEmpty() - chapterIds.toSet()

        if (left.isEmpty()) index - novelId else index + (novelId to left)
    }

    fun cleared() = state.update { emptyMap() }

    /** The folders changed, those of another account: the next [load] reads them. */
    @Synchronized
    fun reset() {
        loaded = false
        state.value = emptyMap()
    }
}
