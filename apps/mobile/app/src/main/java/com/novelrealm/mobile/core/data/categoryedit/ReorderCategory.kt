// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/category/interactor/ReorderCategory.kt.
// Modified for Novel Realm: a failure propagates rather than being logged and returned.
package com.novelrealm.mobile.core.data.categoryedit

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.category.CategoryRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ReorderCategory(private val categoryRepository: CategoryRepository) {

    private val mutex = Mutex()

    suspend fun await(category: Category, newIndex: Int): Result = mutex.withLock {
        val categories = categoryRepository.getAll().filterNot(Category::isSystemCategory).toMutableList()
        val currentIndex = categories.indexOfFirst { it.id == category.id }

        if (currentIndex == -1) return@withLock Result.Unchanged

        categories.add(newIndex, categories.removeAt(currentIndex))
        categoryRepository.updateAllOrders(orderedIds = categories.map { it.id })

        Result.Success
    }

    sealed interface Result {
        data object Success : Result
        data object Unchanged : Result
    }
}
