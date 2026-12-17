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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.reorder.NrReorderState
import com.novelrealm.mobile.core.designsystem.reorder.reorderHandle
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

@Composable
internal fun CategoryListItem(category: Category, reorder: NrReorderState<*>, actions: CategoryListItemActions,
    modifier: Modifier = Modifier) {
    NrSurface(NrSurfaceSpec(NrSurfaceRole.Raised, NrShape.medium, NrElevation.raised), modifier) {
        Row(Modifier.fillMaxWidth().clickable(onClick = actions.onRename).padding(vertical = NrSpace.sm)
            .padding(start = NrSpace.sm, end = NrSpace.lg), verticalAlignment = Alignment.CenterVertically) {
            NrIcon(NrIconSpec(Icons.Rounded.DragHandle, stringResource(R.string.library_shelf_reorder_description)),
                Modifier.padding(NrSpace.lg).reorderHandle(reorder, category.id))
            NrText(NrTextRole.Inherit, category.name, Modifier.weight(1f))
            NrIconButton(NrIconButtonSpec(stringResource(R.string.library_shelf_rename_description),
                Icons.Rounded.Edit), actions.onRename)
            NrIconButton(NrIconButtonSpec(stringResource(R.string.common_delete), Icons.Rounded.Delete),
                actions.onDelete)
        }
    }
}
