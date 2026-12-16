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
// SetMangaCategories.kt.
// Modified for Novel Realm: manga renamed novel; a membership the member ends stays as a stamped removal, so that it
// reaches the other devices; the repository's failures propagate rather than being logged.
package com.novelrealm.mobile.core.data.category

class SetNovelCategories(private val novelCategoryRepository: NovelCategoryRepository) {

    suspend fun await(novelId: Long, categoryIds: List<Long>) =
        novelCategoryRepository.setNovelCategories(novelId, categoryIds)
}
