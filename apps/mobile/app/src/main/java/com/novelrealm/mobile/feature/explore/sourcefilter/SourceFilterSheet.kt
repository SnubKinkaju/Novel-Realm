// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/
// SourceFilterDialog.kt (SourceFilterDialog).
// Modified for Novel Realm: the sheet and the buttons of the Nr* kit; the labels a source gives by key show in the
// language of the app.
package com.novelrealm.mobile.feature.explore.sourcefilter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider

@Composable
fun SourceFilterSheet(filters: FilterList, events: SourceFilterEvents, modifier: Modifier = Modifier) {
    val updateFilters = { events.onUpdate(filters) }

    AdaptiveSheet(onDismissRequest = events.onDismiss, modifier = modifier) {
        LazyColumn {
            stickyHeader {
                Row(Modifier.background(MaterialTheme.colorScheme.background).padding(NrSpace.sm)) {
                    NrButton(NrButtonSpec(stringResource(R.string.common_reset), NrButtonKind.Text), events.onReset)

                    Spacer(Modifier.weight(1f))

                    NrButton(NrButtonSpec(stringResource(R.string.common_filter_label)), {
                        events.onFilter()
                        events.onDismiss()
                    })
                }

                NrDivider()
            }

            items(filters) { FilterItem(it, updateFilters) }
        }
    }
}

/**
 * What the sheet does: close, reset the filters, search with them, and hand back the list whose filter changed in
 * place. The list it hands back is captured by the rows, so a new list from [onUpdate] redraws every row, as in Mihon.
 */
data class SourceFilterEvents(
    val onDismiss: () -> Unit,
    val onReset: () -> Unit,
    val onFilter: () -> Unit,
    val onUpdate: (FilterList) -> Unit,
)
