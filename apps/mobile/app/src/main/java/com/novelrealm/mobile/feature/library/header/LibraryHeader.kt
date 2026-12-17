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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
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
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuButton
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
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
            NrIconButton(NrIconButtonSpec(stringResource(R.string.common_filter_label), Icons.Rounded.FilterList,
                highlighted = header.hasActiveFilters), actions.filter)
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
        NrText(NrTextRole.Inherit, header.title, Modifier.weight(1f, false),
            NrTextOptions(maxLines = 1, overflow = TextOverflow.Ellipsis))

        header.count?.let { count ->
            Pill(count.toString(), color = MaterialTheme.colorScheme.onBackground.copy(alpha = pillAlpha),
                style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun LibraryOverflow(actions: LibraryHeaderActions) {
    val items = listOfNotNull(
        actions.updateLibrary?.let { NrMenuItemSpec(stringResource(R.string.library_refresh_label), it) },
        actions.updateCategory?.let { NrMenuItemSpec(stringResource(R.string.library_update_shelf_label), it) },
        NrMenuItemSpec(stringResource(R.string.download_queue_title), actions.openDownloadQueue),
        NrMenuItemSpec(stringResource(R.string.library_open_random_label), actions.openRandom),
        NrMenuItemSpec(stringResource(R.string.library_manage_shelves_label), actions.editCategories),
    )

    NrMenuButton(items)
}
