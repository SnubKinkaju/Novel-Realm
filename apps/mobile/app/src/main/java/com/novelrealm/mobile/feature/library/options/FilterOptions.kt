// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.options

import androidx.compose.runtime.Composable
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

