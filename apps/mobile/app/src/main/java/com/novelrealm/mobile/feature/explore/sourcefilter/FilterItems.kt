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
// SourceFilterDialog.kt (FilterItem and the conversions of the tri-state).
// Modified for Novel Realm: the rows of the kit's setting items, and the labels of FilterLabel.
package com.novelrealm.mobile.feature.explore.sourcefilter

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem
import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import com.novelrealm.mobile.core.designsystem.settingsitem.HeadingItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SelectItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SelectSetting
import com.novelrealm.mobile.core.designsystem.settingsitem.SortItem
import com.novelrealm.mobile.core.designsystem.settingsitem.TextItem
import com.novelrealm.mobile.core.designsystem.settingsitem.TriStateItem
import com.novelrealm.mobile.core.designsystem.surface.NrDivider

/** The label of a filter or an option: the app's for a key of [FilterLabel], otherwise the site's own text. */
@Composable
internal fun filterLabel(text: String): String = FilterLabel.of(text)?.let { stringResource(it.label) } ?: text

@Composable
internal fun FilterItem(filter: Filter<*>, onUpdate: () -> Unit) {
    when (filter) {
        is Filter.Header -> HeadingItem(filterLabel(filter.name))
        is Filter.Separator -> NrDivider()
        is Filter.CheckBox -> CheckboxItem(filterLabel(filter.name), filter.state) {
            filter.state = !filter.state
            onUpdate()
        }
        is Filter.TriState -> TriStateItem(filterLabel(filter.name), filter.state.toChoice(), { choice ->
            filter.state = choice.toTriState()
            onUpdate()
        })
        is Filter.Text -> TextItem(filterLabel(filter.name), filter.state, { text ->
            filter.state = text
            onUpdate()
        })
        is Filter.Select<*> -> SelectFilterItem(filter, onUpdate)
        is Filter.Sort -> SortFilterItem(filter, onUpdate)
        is Filter.Group<*> -> CollapsibleBox(filterLabel(filter.name)) {
            Column { filter.state.filterIsInstance<Filter<*>>().forEach { FilterItem(it, onUpdate) } }
        }
    }
}

@Composable
private fun SelectFilterItem(filter: Filter.Select<*>, onUpdate: () -> Unit) {
    val options = filter.values.map { filterLabel(it.toString()) }

    SelectItem(SelectSetting(filterLabel(filter.name), options), filter.state, { index ->
        filter.state = index
        onUpdate()
    })
}

@Composable
private fun SortFilterItem(filter: Filter.Sort, onUpdate: () -> Unit) {
    CollapsibleBox(filterLabel(filter.name)) {
        Column {
            filter.values.forEachIndexed { index, item ->
                val selection = filter.state
                val ascending = selection?.ascending?.takeIf { index == selection.index }

                SortItem(filterLabel(item), sortDescending = ascending?.not(), onClick = {
                    filter.state = Filter.Sort.Selection(index, sortAscending(selection, index))
                    onUpdate()
                })
            }
        }
    }
}

/** Mihon's sort: the selected order turns around, another keeps the direction, ascending at first. */
internal fun sortAscending(selection: Filter.Sort.Selection?, index: Int): Boolean = when {
    selection == null -> true
    selection.index == index -> !selection.ascending
    else -> selection.ascending
}

private fun Int.toChoice(): FilterChoice = when (this) {
    Filter.TriState.STATE_INCLUDE -> FilterChoice.Include
    Filter.TriState.STATE_EXCLUDE -> FilterChoice.Exclude
    else -> FilterChoice.Any
}

private fun FilterChoice.toTriState(): Int = when (this) {
    FilterChoice.Any -> Filter.TriState.STATE_IGNORE
    FilterChoice.Include -> Filter.TriState.STATE_INCLUDE
    FilterChoice.Exclude -> Filter.TriState.STATE_EXCLUDE
}
