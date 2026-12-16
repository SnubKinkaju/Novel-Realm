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
// app/src/main/java/eu/kanade/presentation/library/components/LibraryToolbar.kt.
// Modified for Novel Realm: the kit's search bar and selection bar; the shell's bell beside the filter; the screen of
// the categories in the overflow; the update entries shown once the library update runs on the phone.
package com.novelrealm.mobile.feature.library.header

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.appbar.SelectionAppBar
import com.novelrealm.mobile.core.designsystem.appbar.SelectionBarOptions
import com.novelrealm.mobile.core.designsystem.appbar.SelectionScopeActions
import com.novelrealm.mobile.core.designsystem.badge.Pill
import com.novelrealm.mobile.core.ui.notification.NotificationBell

private const val PILL_ALPHA_DARK = 0.12f
private const val PILL_ALPHA_LIGHT = 0.08f

/** What the bar shows: its title and count, the search, whether a filter is on, and how many novels are selected. */
internal data class LibraryHeaderContent(
    val title: String,
    val count: Int?,
    val searchQuery: String?,
    val hasActiveFilters: Boolean,
    val selectedCount: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryHeader(header: LibraryHeaderContent, actions: LibraryHeaderActions,
    scrollBehavior: TopAppBarScrollBehavior?, modifier: Modifier = Modifier) {
    if (header.selectedCount > 0) {
        val selection = actions.selection

        SelectionAppBar(SelectionBarOptions(header.selectedCount, selection.clear, WindowInsets(0)), modifier) {
            SelectionScopeActions(selection.selectAll, onInvert = selection.invert)
        }

        return
    }

    SearchToolbar(header.searchQuery, actions.search, modifier, SearchToolbarOptions(
        titleContent = { HeaderTitle(header) },
        actions = {
            val filterTint = if (header.hasActiveFilters) MaterialTheme.colorScheme.primary
                else LocalContentColor.current

            IconButton(actions.filter) {
                Icon(Icons.Rounded.FilterList, stringResource(R.string.common_filter_label), tint = filterTint)
            }

            LibraryOverflow(actions)
            NotificationBell(actions.bell)
        },
        scrollBehavior = scrollBehavior,
        windowInsets = WindowInsets(0),
    ))
}

@Composable
private fun HeaderTitle(header: LibraryHeaderContent) {
    val pillAlpha = if (isSystemInDarkTheme()) PILL_ALPHA_DARK else PILL_ALPHA_LIGHT

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(header.title, Modifier.weight(1f, false), maxLines = 1, overflow = TextOverflow.Ellipsis)

        header.count?.let { count ->
            Pill(count.toString(), color = MaterialTheme.colorScheme.onBackground.copy(alpha = pillAlpha),
                style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun LibraryOverflow(actions: LibraryHeaderActions) {
    var open by remember { mutableStateOf(false) }
    val pick = { action: () -> Unit ->
        open = false
        action()
    }

    Box {
        IconButton({ open = true }) {
            Icon(Icons.Rounded.MoreVert, stringResource(R.string.common_more_options_description))
        }

        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.updateLibrary?.let { update ->
                DropdownMenuItem({ Text(stringResource(R.string.library_refresh_label)) }, { pick(update) })
            }

            actions.updateCategory?.let { update ->
                DropdownMenuItem({ Text(stringResource(R.string.library_update_shelf_label)) }, { pick(update) })
            }

            DropdownMenuItem({ Text(stringResource(R.string.library_open_random_label)) },
                { pick(actions.openRandom) })
            DropdownMenuItem({ Text(stringResource(R.string.library_manage_shelves_label)) },
                { pick(actions.editCategories) })
        }
    }
}
