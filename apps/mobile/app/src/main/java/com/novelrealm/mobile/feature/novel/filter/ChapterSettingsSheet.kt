// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.filter

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.client.model.ChapterViewRequest
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.settingsitem.RadioItem
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialog
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialogPaddings
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState

@Composable
internal fun ChapterSettingsSheet(page: NovelDetailUiState, onAction: (NovelDetailAction) -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    var gestures by rememberSaveable { mutableStateOf(false) }
    val saved = page.savedView
    val write: (ChapterViewRequest) -> Unit = { if (!page.viewSaving) onAction(NovelDetailAction.ApplyView(false, it,
        keepOpen = true)) }
    TabbedDialog(onDismissRequest = { onAction(NovelDetailAction.ShowFilters(false)) },
        tabOverflowMenuContent = { close ->
            DropdownMenuItem(text = { Text("Définir par défaut") }, enabled = saved != null,
                onClick = { close(); confirm = true })
            DropdownMenuItem(text = { Text("Réinitialiser") }, onClick = { close(); write(InheritedView) })
            DropdownMenuItem(text = { Text("Gestes de balayage") }, onClick = { close(); gestures = true })
        }) { index ->

        ChapterSettingsPage(page, index, write, onAction)
    }

    if (confirm) {
        NrConfirmDialog(NrConfirmation("Paramètres des chapitres",
            "Utiliser ces paramètres par défaut pour vos romans ?", "OK"), NrConfirmEvents({
            confirm = false
            saved?.let { onAction(NovelDetailAction.ApplyView(true, it.effective, keepOpen = true)) }
        }, { confirm = false }))
    }

    if (gestures) AlertDialog(onDismissRequest = { gestures = false }, title = { Text("Gestes de balayage") },
        text = { Column { ChapterSwipeMode.entries.forEach {
            RadioItem(it.label, it == page.swipes) { onAction(NovelDetailAction.SetSwipes(it)); gestures = false }
        } } }, confirmButton = { TextButton({ gestures = false }) { Text("Fermer") } })
}

@Composable
private fun ChapterSettingsPage(page: NovelDetailUiState, index: Int, write: (ChapterViewRequest) -> Unit,
    onAction: (NovelDetailAction) -> Unit) {
    val saved = page.savedView
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(vertical = TabbedDialogPaddings.Vertical)) {
        if (saved != null) when (index) {
            0 -> ReadSettings(saved.effective, saved.overrides, write)
            1 -> SortSettings(saved.effective, saved.overrides, write)
            2 -> DisplaySettings(saved.effective, saved.overrides, write)
        } else if (page.viewError == null) LinearProgressIndicator(Modifier.fillMaxWidth())

        page.viewError?.let {
            Text(it, Modifier.padding(horizontal = TabbedDialogPaddings.Horizontal),
                color = MaterialTheme.colorScheme.error)

            if (saved == null) TextButton({ onAction(NovelDetailAction.ShowFilters(true)) }) { Text("Réessayer") }
        }
    }
}
