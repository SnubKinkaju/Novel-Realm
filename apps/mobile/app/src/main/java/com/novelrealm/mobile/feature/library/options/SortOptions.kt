// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.options

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.designsystem.settingsitem.BaseSortItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SortItem
import kotlin.random.Random

private val sorts = listOf(
    LibraryBrowseSort.TITLE to "Alphabétiquement",
    LibraryBrowseSort.TOTAL_CHAPTERS to "Total de chapitres",
    LibraryBrowseSort.LAST_READ to "Dernier lu",
    LibraryBrowseSort.LAST_UPDATE to "Dernière vérification des mises à jour",
    LibraryBrowseSort.UNREAD to "Nombre de non-lus",
    LibraryBrowseSort.LATEST_CHAPTER to "Dernier chapitre",
    LibraryBrowseSort.CHAPTER_FETCH_DATE to "Date de récupération du chapitre",
    LibraryBrowseSort.ADDED to "Date ajoutée",
    LibraryBrowseSort.RANDOM to "Aléatoire",
)

@Composable
internal fun SortOptions(criteria: LibraryCriteria, change: (LibraryCriteria) -> Unit) {
    sorts.forEach { (mode, label) ->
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
