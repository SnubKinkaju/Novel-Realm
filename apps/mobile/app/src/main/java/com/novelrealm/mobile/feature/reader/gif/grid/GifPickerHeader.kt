package com.novelrealm.mobile.feature.reader.gif.grid

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import com.novelrealm.mobile.core.designsystem.chip.NrFilterPills
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.field.NrPillSearchField
import com.novelrealm.mobile.core.designsystem.field.NrPillSearchSpec
import com.novelrealm.mobile.core.designsystem.field.rememberDraftFieldState
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.feature.reader.gif.picker.GifShelf

/** KLIPY's terms ask for « Search KLIPY » as the placeholder of the search. */
private const val PLACEHOLDER = "Rechercher sur KLIPY"
private const val PROVIDER_MARK = "KLIPY"

/** Once the reader types, the placeholder is gone: the mark at the end of the field keeps the source named. */
@Composable
internal fun GifSearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val field = rememberDraftFieldState(query)

    NrPillSearchField(field.value, { field.edit(it)?.let(onQueryChange) },
        NrPillSearchSpec(PLACEHOLDER, mark = PROVIDER_MARK.takeIf { field.value.text.isNotEmpty() }), modifier)
}

/**
 * The chips under the search: the trending GIFs, the favourites with their count, then the quick searches. None is
 * chosen while the reader types; choosing one puts the keyboard away.
 */
@Composable
internal fun GifShelves(selected: GifShelf?, favorites: Int, onSelect: (GifShelf) -> Unit) {
    val focusManager = LocalFocusManager.current
    val choices = GifShelf.entries.map { shelf ->
        NrChoice<GifShelf?>(shelf, shelf.label, favorites.toLong().takeIf { shelf == GifShelf.FAVORITES })
    }

    NrFilterPills(NrChoiceGroup(choices, selected), { shelf ->
        focusManager.clearFocus()
        shelf?.let(onSelect)
    }, Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = NrSpace.md, vertical = NrSpace.xs))
}
