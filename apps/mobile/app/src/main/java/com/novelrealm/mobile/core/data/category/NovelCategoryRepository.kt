// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/category/CategoryRepositoryImpl.kt (the
// categories of a novel) and the setMangaCategories of data/src/main/java/tachiyomi/data/manga/MangaRepositoryImpl.kt.
// Modified for Novel Realm: manga renamed novel; setting a novel's categories flips only the pairs that change, and a
// removal stays as a stamped tombstone so that it travels, rather than deleting every pair and inserting them again.
package com.novelrealm.mobile.core.data.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NovelCategoryRepository(private val handler: DatabaseHandler) {

    suspend fun getCategoriesByNovelId(novelId: Long): List<Category> = handler.await {
        categoryQueries.getCategoriesByNovelId(novelId).awaitAsList().map { it.toCategory() }
    }

    fun getCategoriesByNovelIdAsFlow(novelId: Long): Flow<List<Category>> =
        handler.subscribeToList { categoryQueries.getCategoriesByNovelId(novelId) }
            .map { rows -> rows.map { it.toCategory() } }

    suspend fun getCategoriesByNovelIds(novelIds: List<Long>): Map<Long, List<Category>> = handler.await {
        categoryQueries.getCategoriesByNovelIds(novelIds).awaitAsList().groupBy({ it.novel_id }, { it.toCategory() })
    }

    /** Puts the novel in exactly [categoryIds]; the system category is implied by none. */
    suspend fun setNovelCategories(novelId: Long, categoryIds: List<Long>) = handler.write {
        val queries = database.novel_categoryQueries
        val wanted = categoryIds.filter { it > 0 }.toSet()
        val members = queries.getMembershipsByNovelId(novelId).awaitAsList().filter { it.member }.map { it.category_id }

        (members - wanted).forEach { queries.setMember(novelId, it, false, stamp) }
        (wanted - members.toSet()).forEach { queries.setMember(novelId, it, true, stamp) }
    }

    /** Forgets the pushed removals older than [before], which no device can push back any more. */
    suspend fun purgeTombstones(before: Instant): Long = handler.write {
        database.novel_categoryQueries.purgeTombstones(before.toEpochMilliseconds())
    }
}
