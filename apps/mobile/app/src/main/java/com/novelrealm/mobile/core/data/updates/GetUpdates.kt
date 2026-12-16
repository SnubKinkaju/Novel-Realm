// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/updates/interactor/GetUpdates.kt.
// Modified for Novel Realm: no scanlator exclusion; the filters of the updates in one UpdatesFilter; the dispatcher
// its screen builds the rows on, Mihon's Dispatchers.Default.
package com.novelrealm.mobile.core.data.updates

import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

/** The updates read, and [computation], where its screen turns them into rows off the main thread, as Mihon does. */
class GetUpdates(
    private val repository: UpdatesRepository,
    val computation: CoroutineDispatcher = Dispatchers.Default,
) {

    suspend fun await(read: Boolean, after: Instant): List<UpdatesWithRelations> =
        repository.awaitWithRead(read, after, limit = LIMIT)

    fun subscribe(after: Instant, filter: UpdatesFilter): Flow<List<UpdatesWithRelations>> =
        repository.subscribeAll(after, limit = LIMIT, filter = filter)

    fun subscribe(read: Boolean, after: Instant): Flow<List<UpdatesWithRelations>> =
        repository.subscribeWithRead(read, after, limit = LIMIT)

    private companion object {
        const val LIMIT = 500L
    }
}
