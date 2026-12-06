// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.filter

import androidx.compose.runtime.Composable
import com.novelrealm.client.model.ChapterDirection
import com.novelrealm.client.model.ChapterDisplay
import com.novelrealm.client.model.ChapterReadFilter
import com.novelrealm.client.model.ChapterSort
import com.novelrealm.client.model.ChapterViewRequest
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem
import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import com.novelrealm.mobile.core.designsystem.settingsitem.RadioItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SortItem
import com.novelrealm.mobile.core.designsystem.settingsitem.TriStateItem

@Composable
internal fun ReadSettings(view: ChapterViewRequest, base: ChapterViewRequest, write: (ChapterViewRequest) -> Unit) {
    val state = when (view.readFilter) {
        ChapterReadFilter.UNREAD -> FilterChoice.Include
        ChapterReadFilter.READ -> FilterChoice.Exclude
        else -> FilterChoice.Any
    }

    TriStateItem("Non lus", state, { next ->
        val read = when (next) {
            FilterChoice.Any -> ChapterReadFilter.ALL
            FilterChoice.Include -> ChapterReadFilter.UNREAD
            FilterChoice.Exclude -> ChapterReadFilter.READ
        }

        write(base.copy(readFilter = read))
    })

    CheckboxItem("Favori", view.bookmarkedOnly == true) { write(base.copy(bookmarkedOnly =
        view.bookmarkedOnly != true)) }
    CheckboxItem("En cours", view.readFilter == ChapterReadFilter.IN_PROGRESS) {
        write(base.copy(readFilter = if (view.readFilter == ChapterReadFilter.IN_PROGRESS) ChapterReadFilter.ALL
            else ChapterReadFilter.IN_PROGRESS))
    }
}

@Composable
internal fun SortSettings(view: ChapterViewRequest, base: ChapterViewRequest, write: (ChapterViewRequest) -> Unit) {
    val choices = listOf(ChapterSort.NUMBER to "Par numéro de chapitre", ChapterSort.ADDED_AT to "Par date d’ajout",
        ChapterSort.TITLE to "Par titre")
    choices.forEach { (mode, label) ->
        val selected = mode == view.sortBy
        val descending = view.sortDirection == ChapterDirection.DESC
        SortItem(label, descending.takeIf { selected }) {
            val direction = if (selected && !descending) ChapterDirection.DESC else ChapterDirection.ASC
            write(base.copy(sortBy = mode, sortDirection = direction))
        }
    }
}

@Composable
internal fun DisplaySettings(view: ChapterViewRequest, base: ChapterViewRequest, write: (ChapterViewRequest) -> Unit) {
    RadioItem("Titre du chapitre", view.displayMode != ChapterDisplay.NUMBER_ONLY) {
        write(base.copy(displayMode = ChapterDisplay.TITLE_AND_NUMBER))
    }

    RadioItem("Numéro de chapitre", view.displayMode == ChapterDisplay.NUMBER_ONLY) {
        write(base.copy(displayMode = ChapterDisplay.NUMBER_ONLY))
    }
}
