// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/category/model/Category.kt and
// NewCategory.kt.
// Modified for Novel Realm: the uuid that names a category on every device; no Java serialization.
package com.novelrealm.mobile.core.data.category

import com.novelrealm.mobile.core.database.GetCategoriesByNovelIds
import com.novelrealm.mobile.core.database.Category as CategoryRow

data class Category(val id: Long, val uuid: String, val name: String, val order: Long, val flags: Long) {

    val isSystemCategory: Boolean = id == UNCATEGORIZED_ID

    companion object {
        const val UNCATEGORIZED_ID = 0L
    }
}

/** A category to create, under a fresh uuid unless it names its own, as the debug seed's shelves do. */
data class NewCategory(val name: String, val flags: Long, val uuid: String? = null)

internal fun CategoryRow.toCategory(): Category = Category(id, uuid, name, order, flags)

internal fun GetCategoriesByNovelIds.toCategory(): Category = Category(id, uuid, name, order, flags)

/** The categories a list keeps: in one of [included] when it names any, and in none of [excluded]. */
data class CategoryFilter(val included: Set<Long> = emptySet(), val excluded: Set<Long> = emptySet())
