// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/category/CategoryViewModel.kt
// (CategoryScreenState and CategoryDialog).
// Modified for Novel Realm: one data class whose loading is a flag, as every state of the app is.
package com.novelrealm.mobile.feature.library.category

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.category.Category

@Immutable
data class CategoryUiState(
    val isLoading: Boolean = true,
    val categories: List<Category> = emptyList(),
    val dialog: CategoryDialog? = null,
) {
    val isEmpty: Boolean get() = categories.isEmpty()
}

sealed interface CategoryDialog {
    data object Create : CategoryDialog

    data class Rename(val category: Category) : CategoryDialog

    data class Delete(val category: Category) : CategoryDialog
}
