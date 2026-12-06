// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.catalogmihon

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem
import com.novelrealm.mobile.core.designsystem.settingsitem.HeadingItem
import com.novelrealm.mobile.core.designsystem.settingsitem.RadioItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SliderItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SliderSetting
import com.novelrealm.mobile.core.designsystem.settingsitem.SortItem
import com.novelrealm.mobile.core.designsystem.settingsitem.TriStateItem
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialog

private val ColumnRange = 1..6

@Composable
internal fun GallerySheet(state: LibraryGalleryState, change: (LibraryGalleryState) -> Unit) {
    TabbedDialog({ change(state.copy(sheet = false)) }) { page ->
        Column {
            when (page) {
                0 -> TriStateItem("Non lus", state.filter, { change(state.copy(filter = it)) })
                1 -> listOf("Titre", "Date d’ajout").forEachIndexed { index, title ->
                    SortItem(title, state.descending.takeIf { state.sortBy == index }) { change(state.sort(index)) }
                }
                else -> {
                    HeadingItem("Mode d’affichage")
                    RadioItem("Grille compacte", !state.comfortable) { change(state.copy(comfortable = false)) }
                    RadioItem("Grille confortable", state.comfortable) { change(state.copy(comfortable = true)) }
                    SliderItem(SliderSetting("Colonnes en mode portrait", ColumnRange), state.columns,
                        { change(state.copy(columns = it)) })
                    CheckboxItem("Afficher les catégories", state.showTabs) {
                        change(state.copy(showTabs = !state.showTabs))
                    }
                }
            }
        }
    }
}
