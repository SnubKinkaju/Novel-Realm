// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/category/interactor/
// SetSortModeForCategory.kt, SetDisplayMode.kt and ResetCategoryFlags.kt.
// Modified for Novel Realm: the three settings of the library's display in one file.
package com.novelrealm.mobile.core.data.categoryedit

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.category.CategoryRepository
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.library.LibrarySort
import com.novelrealm.mobile.core.preference.library.plus
import kotlin.random.Random

class SetSortModeForCategory(
    private val preferences: LibraryPreferences,
    private val categoryRepository: CategoryRepository,
) {

    suspend fun await(categoryId: Long?, type: LibrarySort.Type, direction: LibrarySort.Direction) {
        val category = categoryId?.let { categoryRepository.get(it) }
        val flags = (category?.flags ?: 0) + type + direction

        if (type == LibrarySort.Type.Random) preferences.randomSortSeed.set(Random.nextInt())

        if (category != null && preferences.categorizedDisplaySettings.get()) {
            categoryRepository.updateFlags(categoryId = category.id, flags = flags)
        } else {
            preferences.sortingMode.set(LibrarySort(type, direction))
            categoryRepository.updateAllFlags(flags)
        }
    }

    suspend fun await(category: Category?, type: LibrarySort.Type, direction: LibrarySort.Direction) =
        await(category?.id, type, direction)
}

class SetDisplayMode(private val preferences: LibraryPreferences) {

    fun await(display: LibraryDisplayMode) = preferences.displayMode.set(display)
}

class ResetCategoryFlags(
    private val preferences: LibraryPreferences,
    private val categoryRepository: CategoryRepository,
) {

    suspend fun await() {
        val sort = preferences.sortingMode.get()

        categoryRepository.updateAllFlags(sort.type + sort.direction)
    }
}
