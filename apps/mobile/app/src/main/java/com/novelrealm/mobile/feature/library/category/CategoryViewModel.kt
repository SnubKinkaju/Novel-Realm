// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/category/CategoryViewModel.kt.
// Modified for Novel Realm: one entry for the screen's actions; no error toast, the interactors' failures reaching
// the app's handler as every write's do.
package com.novelrealm.mobile.feature.library.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.library.shelf.CategoryEditRepository
import com.novelrealm.mobile.di.appContainer
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CategoryViewModel(private val categoryEditRepository: CategoryEditRepository) : ViewModel() {

    private val dialog = MutableStateFlow<CategoryDialog?>(null)

    val uiState: StateFlow<CategoryUiState> = combine(categoryEditRepository.categories(), dialog) { list, shown ->
        CategoryUiState(isLoading = false, categories = list, dialog = shown)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), CategoryUiState())

    fun onAction(action: CategoryAction) {
        when (action) {
            is CategoryAction.ShowDialog -> dialog.value = action.dialog
            CategoryAction.DismissDialog -> dialog.value = null
            is CategoryAction.Create -> viewModelScope.launch { categoryEditRepository.create(action.name) }
            is CategoryAction.Rename -> viewModelScope.launch {
                categoryEditRepository.rename(action.category.id, action.name)
            }
            // The deletion ends even when the screen is left while it runs
            is CategoryAction.Delete -> viewModelScope.launch {
                withContext(NonCancellable) { categoryEditRepository.delete(action.categoryId) }
            }
            is CategoryAction.ChangeOrder -> viewModelScope.launch {
                categoryEditRepository.reorder(action.category, action.newIndex)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { CategoryViewModel(appContainer().library.categoryEditRepository) }
        }
    }
}
