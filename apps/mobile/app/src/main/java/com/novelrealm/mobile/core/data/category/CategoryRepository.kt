// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/category/CategoryRepositoryImpl.kt.
// Modified for Novel Realm: the reads of a novel's categories moved to NovelCategoryRepository; every write is a funnel
// that stamps the fields it sets and marks the category for the sync; a new category takes a fresh uuid; a deletion is
// a stamped tombstone; a reorder writes only the categories whose position changed, since two devices may have given
// two categories the same one.
package com.novelrealm.mobile.core.data.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.write.WriteScope
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CategoryRepository(private val handler: DatabaseHandler) {

    suspend fun get(id: Long): Category? = handler.await {
        categoryQueries.getCategory(id).awaitAsOneOrNull()?.toCategory()
    }

    /** The categories every screen lists: the system one and the named ones alive, in their order. */
    suspend fun getAll(): List<Category> = handler.await {
        categoryQueries.getCategories().awaitAsList().map { it.toCategory() }
    }

    fun getAllAsFlow(): Flow<List<Category>> =
        handler.subscribeToList { categoryQueries.getCategories() }.map { rows -> rows.map { it.toCategory() } }

    suspend fun insert(category: NewCategory) = insertAll(listOf(category))

    suspend fun insertAll(categories: List<NewCategory>) = handler.write {
        categories.forEach { insertCategory(it) }
    }

    suspend fun updateName(categoryId: Long, name: String) = handler.write {
        database.categoryQueries.updateName(name, stamp, categoryId)
    }

    suspend fun updateFlags(categoryId: Long, flags: Long) = handler.write {
        database.categoryQueries.updateFlags(flags, stamp, categoryId)
    }

    suspend fun updateAllFlags(flags: Long) = handler.write {
        database.categoryQueries.updateAllFlags(flags, stamp)
    }

    /** Gives the user categories the order of [orderedIds], those it leaves out after them in their current order. */
    suspend fun updateAllOrders(orderedIds: List<Long>) = handler.write {
        val queries = database.categoryQueries
        val current = queries.getCategories().awaitAsList().filter { it.id > 0 }
        val known = current.map { it.id }.toSet()
        val ids = orderedIds.filter { it in known } + current.map { it.id }.filterNot { it in orderedIds }
        val orders = current.associate { it.id to it.order }

        ids.forEachIndexed { index, id ->
            if (orders[id] != index.toLong()) queries.updateOrder(index.toLong(), stamp, id)
        }
    }

    suspend fun delete(categoryId: Long) = handler.write {
        database.categoryQueries.delete(stamp, categoryId)
    }
}

private suspend fun WriteScope.insertCategory(category: NewCategory) {
    database.categoryQueries.insert(category.uuid ?: UUID.randomUUID().toString(), category.name, stamp, category.flags)
}
