// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.feature.library.options

import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.data.library.display.MAX_LIBRARY_COLUMNS
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialogPaddings
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem
import com.novelrealm.mobile.core.designsystem.settingsitem.HeadingItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SliderItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SliderSetting
import com.novelrealm.mobile.core.designsystem.spacing.WrappingRow

@Composable
internal fun DisplayOptions(display: LibraryDisplay, change: (LibraryDisplay) -> Unit) {
    HeadingItem("Mode d’affichage")
    WrappingRow(8.dp, Modifier.fillMaxWidth().padding(
        start = TabbedDialogPaddings.Horizontal, end = TabbedDialogPaddings.Horizontal,
        bottom = TabbedDialogPaddings.Vertical,
    )) {
        LibraryLayout.labels.forEach { (layout, text) ->
            FilterChip(selected = display.layout == layout, onClick = { change(display.copy(layout = layout)) },
                label = { Text(text) })
        }
    }

    if (display.layout != LibraryLayout.LIST) ColumnCount(display, change)
    HeadingItem("Superposition")
    CheckboxItem("Chapitres téléchargés", display.downloadBadge) {
        change(display.copy(downloadBadge = !display.downloadBadge))
    }

    CheckboxItem("Chapitres non lus", display.unreadBadge) { change(display.copy(unreadBadge = !display.unreadBadge)) }
    CheckboxItem("Bouton \"Reprendre\"", display.coverPlay) { change(display.copy(coverPlay = !display.coverPlay)) }
    HeadingItem("Onglets")
    CheckboxItem("Afficher les onglets des catégories", display.categoryTabs) {
        change(display.copy(categoryTabs = !display.categoryTabs))
    }

    CheckboxItem("Afficher le nombre d’entrées", display.tabCounts) {
        change(display.copy(tabCounts = !display.tabCounts))
    }
}

@Composable
private fun ColumnCount(display: LibraryDisplay, change: (LibraryDisplay) -> Unit) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val count = if (landscape) display.landscapeColumns else display.portraitColumns
    val setting = SliderSetting("Éléments par ligne", 0..MAX_LIBRARY_COLUMNS,
        valueText = if (count == 0) "Auto" else count.toString(),
        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest)
    SliderItem(setting, count, { value ->
        change(if (landscape) display.copy(landscapeColumns = value) else display.copy(portraitColumns = value))
    })
}
