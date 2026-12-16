// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/category/CategoryScreen.kt and
// app/src/main/java/eu/kanade/presentation/category/CategoryScreen.kt.
// Modified for Novel Realm: the kit's reorder in place of the reorderable library; the screen of a route with its
// way back.
package com.novelrealm.mobile.feature.library.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.FloatingButtonSpec
import com.novelrealm.mobile.core.designsystem.button.ScrollFloatingActionButton
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.reorder.rememberNrReorderState
import com.novelrealm.mobile.core.designsystem.reorder.reorderableItem
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.feature.library.categoryedit.CategoryCreateDialog
import com.novelrealm.mobile.feature.library.categoryedit.CategoryDeleteDialog
import com.novelrealm.mobile.feature.library.categoryedit.CategoryListItem
import com.novelrealm.mobile.feature.library.categoryedit.CategoryListItemActions
import com.novelrealm.mobile.feature.library.categoryedit.CategoryRenameDialog

private val ITEM_SPACING = 8.dp
private val LIST_PADDING = 16.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(onBack: () -> Unit, modifier: Modifier = Modifier,
    viewModel: CategoryViewModel = viewModel(factory = CategoryViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
    val list = rememberLazyListState()

    Scaffold(modifier, bars = ScaffoldBars(
        topBar = { scroll ->
            AppBar(stringResource(R.string.ui_category_edit_label), options = AppBarOptions(navigateUp = onBack,
                scrollBehavior = scroll))
        },
        floatingActionButton = {
            ScrollFloatingActionButton(FloatingButtonSpec(stringResource(R.string.library_shelf_add_label),
                Icons.Rounded.Add) { onAction(CategoryAction.ShowDialog(CategoryDialog.Create)) }, list)
        },
    )) { padding ->
        when {
            state.isLoading -> LoadingScreen(Modifier.padding(padding))
            state.isEmpty ->
                EmptyScreen(stringResource(R.string.library_shelf_manager_empty), Modifier.padding(padding))
            else -> CategoryContent(state.categories, list, padding, onAction)
        }
    }

    CategoryDialogs(state, onAction)
}

@Composable
private fun CategoryContent(categories: List<Category>, list: LazyListState, padding: PaddingValues,
    onAction: (CategoryAction) -> Unit) {
    val reorder = rememberNrReorderState(categories, list, { it.id }) { from, to ->
        categories.getOrNull(from)?.let { onAction(CategoryAction.ChangeOrder(it, to)) }
    }

    LazyColumn(Modifier.fillMaxSize().padding(padding), list,
        contentPadding = PaddingValues(LIST_PADDING), verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
        items(reorder.items, key = { it.id }) { category ->
            CategoryListItem(category, reorder, CategoryListItemActions(
                onRename = { onAction(CategoryAction.ShowDialog(CategoryDialog.Rename(category))) },
                onDelete = { onAction(CategoryAction.ShowDialog(CategoryDialog.Delete(category))) },
            ), Modifier.reorderableItem(this, reorder, category.id))
        }
    }
}

@Composable
private fun CategoryDialogs(state: CategoryUiState, onAction: (CategoryAction) -> Unit) {
    val dismiss = { onAction(CategoryAction.DismissDialog) }
    val names = state.categories.map { it.name }

    when (val dialog = state.dialog) {
        null -> Unit
        CategoryDialog.Create -> CategoryCreateDialog(dismiss, names) { onAction(CategoryAction.Create(it)) }
        is CategoryDialog.Rename -> CategoryRenameDialog(dismiss, names, dialog.category.name) {
            onAction(CategoryAction.Rename(dialog.category, it))
        }
        is CategoryDialog.Delete -> CategoryDeleteDialog(dismiss, dialog.category.name) {
            onAction(CategoryAction.Delete(dialog.category.id))
        }
    }
}
