package com.novelrealm.mobile.core.database.write

/** Told after every committed write of the member's own state, so that the sync schedules a push. */
fun interface DirtySignal {
    fun dirty()

    companion object {
        /** Until the sync exists, or for a profile that never syncs. */
        val NONE = DirtySignal {}
    }
}
