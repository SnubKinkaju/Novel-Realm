// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.header

import com.novelrealm.mobile.core.designsystem.appbar.SelectionScopeActions
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.appbar.SelectionBarOptions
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
import com.novelrealm.mobile.core.designsystem.appbar.AppBarTitle
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SelectionAppBar
import com.novelrealm.mobile.core.ui.notification.NotificationBell
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.shelves.LibraryTask

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryHeader(state: LibraryUiState, query: String?, actions: LibraryHeaderActions,
    scroll: TopAppBarScrollBehavior?) {
    val (change, filter, send) = actions

    if (state.selecting) {
        SelectionAppBar(SelectionBarOptions(state.selectedItems.size, { send(LibraryAction.EndSelection) },
            WindowInsets(0))) {
            SelectionScopeActions({ send(LibraryAction.SelectScope(invert = false)) },
                onInvert = { send(LibraryAction.SelectScope(invert = true)) })
        }
    } else {
        val active = state.criteria.status != null || state.criteria.unread || state.criteria.excludeUnread ||
            state.downloads.filtering
        SearchToolbar(query, change, options = SearchToolbarOptions(titleContent = { AppBarTitle("Bibliothèque") },
            scrollBehavior = scroll, windowInsets = WindowInsets(0), actions = {
                IconButton(filter) { Icon(Icons.Rounded.FilterList, "Filtre",
                    tint = if (active) MaterialTheme.colorScheme.primary else LocalContentColor.current) }
                LibraryOverflow(state, send)
                NotificationBell(actions.bell)
            }))
    }
}

@Composable
private fun LibraryOverflow(state: LibraryUiState, send: (LibraryAction) -> Unit) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        IconButton({ open = true }) { Icon(Icons.Rounded.MoreVert, "Plus d’options") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem({ Text("Mettre à jour la bibliothèque") }, { open = false; send(LibraryAction.Refresh) })
            DropdownMenuItem({ Text("Ouvrir un roman au hasard") }, {
                open = false
                send(LibraryAction.OpenRandom)
            }, enabled = state.visibleItems.isNotEmpty())

            DropdownMenuItem({ Text("Modifier les catégories") }, {
                open = false
                send(LibraryAction.OpenTask(LibraryTask.Manage))
            })
        }
    }
}
