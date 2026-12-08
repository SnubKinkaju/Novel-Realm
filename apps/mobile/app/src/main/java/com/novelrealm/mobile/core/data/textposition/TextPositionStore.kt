package com.novelrealm.mobile.core.data.textposition

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

private const val POSITIONS_KEY = "positions"
private const val SEPARATOR = ':'

/**
 * The positions this device saved as a share of the text of their chapter, by chapter. A position saved otherwise,
 * before the reader counted text or by the web site, counts the pixels of the page scrolled, which the reader converts
 * when it opens the chapter: the saved position of a chapter counts text only while it is the one written here. A
 * chapter leaves the list once read to its end, so that the list stays as short as the readings under way. Without
 * [storage], as in the tests, the list lasts as long as the process.
 */
class TextPositionStore internal constructor(private val storage: SharedPreferences?) {
    constructor(context: Context) : this(context.getSharedPreferences("text-positions", Context.MODE_PRIVATE))

    constructor() : this(null)

    private val positions: MutableMap<Long, Int> by lazy {
        storage?.getStringSet(POSITIONS_KEY, null).orEmpty().mapNotNull { entry ->
            val chapter = entry.substringBefore(SEPARATOR).toLongOrNull()
            val percent = entry.substringAfter(SEPARATOR).toIntOrNull()

            if (chapter != null && percent != null) chapter to percent else null
        }.toMap(HashMap())
    }

    /** Whether [percent], saved for [chapterId], is the share of its text this device wrote. */
    fun countsText(chapterId: Long, percent: Int): Boolean = synchronized(this) { positions[chapterId] == percent }

    fun recordText(chapterId: Long, percent: Int) = change { positions.put(chapterId, percent) != percent }

    fun forget(chapterId: Long) = change { positions.remove(chapterId) != null }

    private fun change(edit: () -> Boolean) {
        synchronized(this) {
            if (edit()) {
                val entries = positions.mapTo(HashSet()) { "${it.key}$SEPARATOR${it.value}" }

                storage?.edit { putStringSet(POSITIONS_KEY, entries) }
            }
        }
    }
}
