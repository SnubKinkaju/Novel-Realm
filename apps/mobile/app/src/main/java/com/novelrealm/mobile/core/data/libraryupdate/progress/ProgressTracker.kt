package com.novelrealm.mobile.core.data.libraryupdate.progress

import com.novelrealm.mobile.core.data.libraryupdate.run.UpdateProgress

/** The active titles and count must describe the same instant even when several sources finish together. */
internal class ProgressTracker(private val total: Int, private val output: UpdateProgress) {
    private val active = mutableMapOf<Long, String>()
    var completed = 0
        private set

    @Synchronized
    fun start(id: Long, title: String) {
        active[id] = title
        output.show(active.values.toList(), completed, total)
    }

    @Synchronized
    fun finish(id: Long) {
        active.remove(id)
        completed++
        output.show(active.values.toList(), completed, total)
    }
}
