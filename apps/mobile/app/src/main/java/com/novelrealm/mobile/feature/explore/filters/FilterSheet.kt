// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.filters

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.appbar.pageChromeColor
import com.novelrealm.mobile.core.designsystem.settingsitem.SelectItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SelectSetting
import com.novelrealm.mobile.core.designsystem.settingsitem.SortItem
import com.novelrealm.mobile.core.designsystem.settingsitem.TriStateItem
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState
import com.novelrealm.mobile.feature.explore.catalog.displayMessage

private val statusSetting = SelectSetting("Statut", ExploreStatus.entries.map { it.label })

/** Mihon's source filter sheet: the filters change a draft, which only « Filtrer » applies. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FilterSheet(state: ExploreUiState, send: (ExploreAction) -> Unit, close: () -> Unit) {
    val draft = state.draft
    val edit: (ExploreFilters) -> Unit = { send(ExploreAction.EditFilters(it)) }

    AdaptiveSheet(onDismissRequest = close) {
        LazyColumn {
            stickyHeader {
                FilterHeader(reset = { send(ExploreAction.ResetFilters) }) {
                    send(ExploreAction.ApplyFilters)
                    close()
                }
            }

            item {
                SelectItem(statusSetting, draft.status.ordinal,
                    onSelect = { edit(draft.copy(status = ExploreStatus.entries[it])) })
            }

            item { SortGroup(draft.sorting) { edit(draft.copy(sorting = draft.sorting.pick(it))) } }

            item { GenreGroup(state, edit, send) }
        }
    }
}

@Composable
private fun FilterHeader(reset: () -> Unit, apply: () -> Unit) {
    Column {
        Row(Modifier.background(pageChromeColor()).padding(8.dp)) {
            TextButton(onClick = reset) { Text("Réinitialiser") }

            Spacer(Modifier.weight(1f))

            Button(onClick = apply) { Text("Filtrer") }
        }

        HorizontalDivider()
    }
}

@Composable
private fun SortGroup(sorting: ExploreSorting, pick: (ExploreSort) -> Unit) {
    CollapsibleBox("Trier par") {
        Column {
            ExploreSort.entries.forEach { sort ->
                SortItem(sort.label, (!sorting.ascending).takeIf { sort == sorting.sort }, onClick = { pick(sort) })
            }
        }
    }
}

@Composable
private fun GenreGroup(state: ExploreUiState, edit: (ExploreFilters) -> Unit, send: (ExploreAction) -> Unit) {
    val draft = state.draft

    CollapsibleBox("Genres") {
        Column {
            state.genres.forEach { genre ->
                TriStateItem(genre.name, draft.choice(genre.id), { edit(draft.choose(genre.id, it)) })
            }

            GenreStatus(state, send)
        }
    }
}

@Composable
private fun GenreStatus(state: ExploreUiState, send: (ExploreAction) -> Unit) {
    if (state.genresLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
    else state.genreError?.let { error ->
        TextButton({ send(ExploreAction.RetryGenres) }) { Text(error.displayMessage() + " · Réessayer") }
    }
}
