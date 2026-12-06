// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.options

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.mobile.core.data.download.DownloadedFilter
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem
import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import com.novelrealm.mobile.core.designsystem.settingsitem.HeadingItem
import com.novelrealm.mobile.core.designsystem.settingsitem.TriStateItem
import com.novelrealm.mobile.core.ui.novel.ReadingStatus as StatusLabel
import com.novelrealm.mobile.feature.library.download.LibraryDownloadAction
import com.novelrealm.mobile.feature.library.download.LibraryDownloadUiState

@Composable
internal fun FilterOptions(criteria: LibraryCriteria, change: (LibraryCriteria) -> Unit) {
    val unread = when {
        criteria.unread -> FilterChoice.Include
        criteria.excludeUnread -> FilterChoice.Exclude
        else -> FilterChoice.Any
    }

    TriStateItem("Non lus", unread, { next ->
        change(criteria.copy(unread = next == FilterChoice.Include, excludeUnread = next == FilterChoice.Exclude,
            page = 0))
    })

    HeadingItem("Statut de lecture")
    StatusLabel.entries.forEach { option ->
        val status = ReadingStatus.entries.first { it.name == option.id }
        CheckboxItem(option.label, status == criteria.status) {
            change(criteria.copy(status = status.takeUnless { it == criteria.status }, page = 0))
        }
    }
}

/** Mihon's « Téléchargés » filter, forced on and fixed while the app shows only what is downloaded. */
@Composable
internal fun DownloadedFilterItem(downloads: LibraryDownloadUiState, send: (LibraryDownloadAction) -> Unit) {
    val choice = when (downloads.effectiveFilter) {
        DownloadedFilter.ANY -> FilterChoice.Any
        DownloadedFilter.INCLUDE -> FilterChoice.Include
        DownloadedFilter.EXCLUDE -> FilterChoice.Exclude
    }
    val change: (FilterChoice) -> Unit = { next ->
        val filter = when (next) {
            FilterChoice.Any -> DownloadedFilter.ANY
            FilterChoice.Include -> DownloadedFilter.INCLUDE
            FilterChoice.Exclude -> DownloadedFilter.EXCLUDE
        }

        send(LibraryDownloadAction.Filter(filter))
    }

    TriStateItem("Téléchargés", choice, change.takeUnless { downloads.downloadedOnly })
}

@Composable
internal fun CheckOption(label: String, value: ToggleableState, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().triStateToggleable(value, role = Role.Checkbox, onClick = click)
        .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { TriStateCheckbox(value, null) }
        Text(label, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}
