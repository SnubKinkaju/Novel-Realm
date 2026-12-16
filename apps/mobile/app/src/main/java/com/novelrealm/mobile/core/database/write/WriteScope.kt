package com.novelrealm.mobile.core.database.write

import com.novelrealm.mobile.core.database.Database

/**
 * What a write transaction sees: the database, and the clock of its profile. A funnel of the member's state takes
 * [stamp], one value for the whole transaction, which also tells the sync that the transaction left rows to push; a
 * write that marks rows for the sync with stamps it already holds calls [markDirty]. An apply of pulled values reports
 * each stamp it takes through [observe]. The clock is persisted once at the end, if a stamp was taken or observed.
 */
class WriteScope internal constructor(val database: Database, private val hlc: Hlc) {

    private var taken: Long? = null

    internal var clockMoved = false
        private set

    internal var dirty = false
        private set

    val stamp: Long
        get() = taken ?: hlc.next().also {
            taken = it
            clockMoved = true
            dirty = true
        }

    fun markDirty() {
        dirty = true
    }

    fun observe(at: Long) {
        hlc.observe(at)
        clockMoved = true
    }
}
