// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/history/HistoryRepositoryImpl.kt.
// Modified for Novel Realm: manga renamed novel; a reading removed by a stamped null rather than deleted, so that the
// removal travels; clearing a novel or the whole History stored as one clear record, which removes every reading
// stamped before it, here and, once pushed, on the account's other devices; the queries run through the profile's
// DatabaseHandler; failures propagate.
package com.novelrealm.mobile.core.data.history

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import com.novelrealm.mobile.core.database.GetHistory
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.profile.ProfileKey
import com.novelrealm.mobile.core.database.write.WriteScope
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The scope of a clear of the whole History. */
const val HISTORY_CLEAR_ALL = "*"

class HistoryRepository(private val handler: DatabaseHandler) {

    fun getHistory(query: String): Flow<List<HistoryWithRelations>> =
        handler.subscribeToList { historyViewQueries.getHistory(query) }
            .map { rows -> rows.map { it.toHistoryWithRelations() } }

    suspend fun getLastHistory(): HistoryWithRelations? = handler.await {
        historyViewQueries.getLatestHistory(::GetHistory).awaitAsOneOrNull()?.toHistoryWithRelations()
    }

    suspend fun getTotalReadDuration(): Long = handler.await { historyQueries.getReadDuration().awaitAsOne() }

    suspend fun getHistoryByNovelId(novelId: Long): List<History> = handler.await {
        historyQueries.getHistoryByNovelId(novelId).awaitAsList().map { it.toHistory() }
    }

    suspend fun getHistoryByNovelIds(novelIds: List<Long>): Map<Long, List<History>> = handler.await {
        historyQueries.getHistoryByNovelIds(novelIds).awaitAsList()
            .groupBy({ it.novel_id }, { it.toHistory() })
    }

    suspend fun upsertHistory(update: HistoryUpdate) = handler.write {
        database.historyQueries.upsert(update.readAt, stamp, update.sessionReadDuration, update.chapterId)
    }

    /** Removes one reading from History. */
    suspend fun resetHistory(historyId: Long) = handler.write {
        database.historyQueries.resetHistoryById(stamp, historyId)
    }

    /** Removes a novel from History, here and on the account's other devices, readings they push late included. */
    suspend fun resetHistoryByNovelId(novelId: Long) = handler.write {
        val scope = database.history_clearQueries.getNovelScope(novelId).awaitAsOneOrNull()

        database.historyQueries.applyClearNovel(stamp, novelId)

        if (scope != null) storeClear(scope, handler.session().key)
    }

    suspend fun deleteAllHistory() = handler.write {
        database.historyQueries.applyClearAll(stamp)
        storeClear(HISTORY_CLEAR_ALL, handler.session().key)
    }

    /** Forgets the removed readings older than [before], which no device can push back any more. */
    suspend fun deleteResetHistory(before: Instant): Long = handler.write {
        database.historyQueries.removeResettedHistory(before.toEpochMilliseconds())
    }
}

// A clear made signed out tidies this phone only: it is never pushed, so it cannot clear an account's History.
private suspend fun WriteScope.storeClear(scope: String, profile: ProfileKey) {
    if (profile == ProfileKey.Local) return

    database.history_clearQueries.insert(scope, stamp)
}
