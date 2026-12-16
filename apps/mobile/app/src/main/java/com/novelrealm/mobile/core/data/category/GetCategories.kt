// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/category/interactor/GetCategories.kt.
// Modified for Novel Realm: manga renamed novel; a novel's categories come from the table of its memberships.
package com.novelrealm.mobile.core.data.category

import kotlinx.coroutines.flow.Flow

class GetCategories(
    private val categoryRepository: CategoryRepository,
    private val novelCategoryRepository: NovelCategoryRepository,
) {

    fun subscribe(): Flow<List<Category>> = categoryRepository.getAllAsFlow()

    fun subscribe(novelId: Long): Flow<List<Category>> = novelCategoryRepository.getCategoriesByNovelIdAsFlow(novelId)

    suspend fun await(): List<Category> = categoryRepository.getAll()

    suspend fun await(novelId: Long): List<Category> = novelCategoryRepository.getCategoriesByNovelId(novelId)
}
