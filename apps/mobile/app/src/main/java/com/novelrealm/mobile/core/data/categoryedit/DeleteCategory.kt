// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/category/interactor/DeleteCategory.kt.
// Modified for Novel Realm: the default category is kept by uuid, and the category sets of the preferences lose the
// category by id or by uuid; a failure propagates rather than being logged and returned.
package com.novelrealm.mobile.core.data.categoryedit

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.category.CategoryRepository
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.settings.DownloadPreferences

class DeleteCategory(
    private val categoryRepository: CategoryRepository,
    private val libraryPreferences: LibraryPreferences,
    private val downloadPreferences: DownloadPreferences,
) {

    suspend fun await(categoryId: Long) {
        val category = categoryRepository.get(categoryId)

        categoryRepository.delete(categoryId)

        if (category != null && libraryPreferences.defaultCategory.get() == category.uuid) {
            libraryPreferences.defaultCategory.delete()
        }

        val references = setOfNotNull(categoryId.toString(), category?.uuid)
        val categoryPreferences = listOf(
            libraryPreferences.updateCategories,
            libraryPreferences.updateCategoriesExclude,
            downloadPreferences.removeExcludeCategories,
            downloadPreferences.downloadNewChapterCategories,
            downloadPreferences.downloadNewChapterCategoriesExclude,
        )

        categoryPreferences.forEach { preference ->
            val ids = preference.get()

            if (ids.any { it in references }) preference.set(ids - references)
        }

        val orderedIds = categoryRepository.getAll().filterNot(Category::isSystemCategory).map { it.id }

        categoryRepository.updateAllOrders(orderedIds = orderedIds)
    }
}
