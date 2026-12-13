// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.options

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.designsystem.settingsitem.BaseSortItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SortItem
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import kotlin.random.Random

private val sorts = listOf(
    LibraryBrowseSort.TITLE to R.string.library_sort_title,
    LibraryBrowseSort.TOTAL_CHAPTERS to R.string.library_sort_total_chapters,
    LibraryBrowseSort.LAST_READ to R.string.library_sort_last_read,
    LibraryBrowseSort.LAST_UPDATE to R.string.library_sort_last_update,
    LibraryBrowseSort.UNREAD to R.string.library_sort_unread,
    LibraryBrowseSort.LATEST_CHAPTER to R.string.library_sort_latest_chapter,
    LibraryBrowseSort.CHAPTER_FETCH_DATE to R.string.library_sort_chapter_fetch_date,
    LibraryBrowseSort.ADDED to R.string.library_sort_date_added,
    LibraryBrowseSort.RANDOM to R.string.library_sort_random,
)

@Composable
internal fun SortOptions(criteria: LibraryCriteria, change: (LibraryCriteria) -> Unit) {
    sorts.forEach { (mode, labelId) ->
        val label = stringResource(labelId)
        val selected = mode == criteria.sort
        val pick = { change(criteria.sortedBy(mode)) }

        if (mode == LibraryBrowseSort.RANDOM) {
            BaseSortItem(label, Icons.Rounded.Refresh.takeIf { selected }, onClick = pick)
        } else {
            SortItem(label, criteria.descending.takeIf { selected }, onClick = pick)
        }
    }
}

/** Mihon's tap on a sort: the selected one flips its direction, another keeps it, and « Aléatoire » reshuffles. */
internal fun LibraryCriteria.sortedBy(mode: LibraryBrowseSort, seed: Int = Random.nextInt()) = when (mode) {
    LibraryBrowseSort.RANDOM -> copy(sort = mode, descending = false, seed = seed, page = 0)
    sort -> copy(descending = !descending, page = 0)
    else -> copy(sort = mode, page = 0)
}
