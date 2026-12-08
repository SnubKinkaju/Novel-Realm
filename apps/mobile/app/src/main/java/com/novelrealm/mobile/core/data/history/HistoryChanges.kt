package com.novelrealm.mobile.core.data.history

import java.util.concurrent.atomic.AtomicLong

/**
 * Counts the changes this app makes to the reading history, so that a screen of it knows when what it holds is old.
 * Every repository that writes a reading reports here: the reader's progress, the read marks of a novel's chapters,
 * and the marks of a library selection.
 */
class HistoryChanges {
    private val count = AtomicLong()

    val version: Long get() = count.get()

    fun changed() {
        count.incrementAndGet()
    }
}
