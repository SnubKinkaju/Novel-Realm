// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88,
// app/src/main/java/eu/kanade/presentation/category/components/CategoryListItem.kt.
// Modified for Novel Realm: the kit's handle of a reorder in place of the reorderable library's.
package com.novelrealm.mobile.feature.library.categoryedit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.designsystem.reorder.NrReorderState
import com.novelrealm.mobile.core.designsystem.reorder.reorderHandle

private val SMALL_PADDING = 8.dp
private val MEDIUM_PADDING = 16.dp

/** What the buttons of a category's row do. */
internal data class CategoryListItemActions(val onRename: () -> Unit, val onDelete: () -> Unit)

@Composable
internal fun CategoryListItem(category: Category, reorder: NrReorderState<*>, actions: CategoryListItemActions,
    modifier: Modifier = Modifier) {
    ElevatedCard(modifier) {
        Row(Modifier.fillMaxWidth().clickable(onClick = actions.onRename).padding(vertical = SMALL_PADDING)
            .padding(start = SMALL_PADDING, end = MEDIUM_PADDING), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.DragHandle, stringResource(R.string.library_shelf_reorder_description),
                Modifier.padding(MEDIUM_PADDING).reorderHandle(reorder, category.id))
            Text(category.name, Modifier.weight(1f))
            IconButton(actions.onRename) {
                Icon(Icons.Rounded.Edit, stringResource(R.string.library_shelf_rename_description))
            }

            IconButton(actions.onDelete) { Icon(Icons.Rounded.Delete, stringResource(R.string.common_delete)) }
        }
    }
}
