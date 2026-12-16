// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/history/interactor/GetHistory.kt and
// domain/src/main/java/tachiyomi/domain/history/interactor/GetTotalReadDuration.kt.
// Modified for Novel Realm: manga renamed novel; the two lookups of the history in one file; the dispatcher its
// screen builds the rows on, Mihon's Dispatchers.Default.
package com.novelrealm.mobile.core.data.history

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

/** The history read, and [computation], where its screen turns it into rows off the main thread, as Mihon does. */
class GetHistory(
    private val repository: HistoryRepository,
    val computation: CoroutineDispatcher = Dispatchers.Default,
) {

    suspend fun await(novelId: Long): List<History> = repository.getHistoryByNovelId(novelId)

    fun subscribe(query: String): Flow<List<HistoryWithRelations>> = repository.getHistory(query)
}

class GetTotalReadDuration(private val repository: HistoryRepository) {

    suspend fun await(): Long = repository.getTotalReadDuration()
}
