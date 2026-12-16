package com.novelrealm.mobile.core.data.sync

import com.novelrealm.mobile.core.database.profile.DatabaseHandler

/**
 * The sync's way into the profile's database: the values it pulled and the answers to what it pushed, each list in one
 * transaction, none of them marking a row for the next push; and the reset that marks every stamped row for one.
 */
class SyncRepository(private val handler: DatabaseHandler) {

    suspend fun applyPulled(values: List<PulledValue>) = handler.write {
        values.forEach { applyPulled(it) }
    }

    suspend fun applyEchoed(values: List<EchoedValue>) = handler.write {
        values.forEach { applyEchoed(it) }
    }

    /** Stores a clear of History another device made and removes the readings stamped before it. */
    suspend fun applyHistoryClear(scope: String, clearedAt: Long) = handler.write {
        applyClearFromSync(scope, clearedAt)
    }

    /** The reading time of a chapter across the account's devices, to which this device adds what it has not sent. */
    suspend fun applyReadDuration(chapterId: Long, total: Long) = handler.write {
        applyDurationFromSync(chapterId, total)
    }

    /** After the server lost the account's state: every row holding a stamp is pushed again. */
    suspend fun markStampedDirty() = handler.write {
        database.novelQueries.markStampedDirty()
        database.chapterQueries.markStampedDirty()
        database.chapter_positionQueries.markStampedDirty()
        database.historyQueries.markStampedDirty()
        database.history_clearQueries.markStampedDirty()
        database.categoryQueries.markStampedDirty()
        database.novel_categoryQueries.markStampedDirty()
        database.synced_preferenceQueries.markStampedDirty()
        markDirty()
    }
}
