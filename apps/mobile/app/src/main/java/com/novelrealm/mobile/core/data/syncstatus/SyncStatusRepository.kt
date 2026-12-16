package com.novelrealm.mobile.core.data.syncstatus

import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.data.syncprofile.ProfileSwitcher
import com.novelrealm.mobile.core.data.syncrun.SyncLoop
import com.novelrealm.mobile.core.data.syncschedule.SyncScheduler
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.profile.MetaKeys
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withTimeoutOrNull

/** The time the sign-out gives the changes waiting to reach the server. */
private val SIGN_OUT_BUDGET = 5.seconds

/**
 * Where the sync of the open profile stands, for the quiet line of the Settings: when it last succeeded, how many
 * changes wait, how many the server refused. [signedIn] is false for the signed-out profile, which never syncs.
 */
data class SyncStatus(
    val signedIn: Boolean,
    val lastSyncAt: Long?,
    val pending: Long,
    val refused: Long,
    val failing: Boolean,
)

/** The sync as the member sees it: its state, a sync on request, and the flush before a sign-out. */
class SyncStatusRepository(
    private val handler: DatabaseHandler,
    private val loop: SyncLoop,
    private val scheduler: SyncScheduler,
    private val switcher: ProfileSwitcher,
) {

    fun status(): Flow<SyncStatus> = combine(
        handler.subscribeToOne { sync_statusQueries.countPending() },
        handler.subscribeToOne { sync_rejectionQueries.countRejections() },
        handler.subscribeToList { sync_statusQueries.getSyncMeta() },
    ) { pending, refused, meta ->
        val values = meta.associate { it.key to it.value_ }

        SyncStatus(
            signedIn = loop.account != null,
            lastSyncAt = values[MetaKeys.LAST_SYNC_AT]?.toLongOrNull(),
            pending = pending,
            refused = refused,
            failing = values[MetaKeys.LAST_SYNC_ERROR] != null,
        )
    }

    /** A sync now, the member asked for it. */
    fun syncNow() = scheduler.requestSync()

    /**
     * Before a sign-out: the changes waiting go, within 5 s, and the count of those still waiting comes back, 0 when
     * all reached the server or the profile never syncs.
     */
    suspend fun flushBeforeSignOut(): Long {
        if (loop.account == null) return 0

        withTimeoutOrNull(SIGN_OUT_BUDGET) { loop.run() }

        return handler.await { sync_statusQueries.countPending().awaitAsOne() }
    }

    /** The member signs out and removes this phone's data: the account's file goes once the sign-out closed it. */
    suspend fun removeOnSignOut() {
        loop.account?.let { switcher.accountDeleted(it) }
    }
}
