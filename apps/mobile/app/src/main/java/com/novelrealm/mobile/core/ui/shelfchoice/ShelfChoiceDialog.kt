// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.ui.shelfchoice

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem

@Composable
internal fun ShelfChoiceDialog(choice: ShelfChoice, onConfirm: (Set<Long>) -> Unit, onDismiss: () -> Unit,
    onManage: (() -> Unit)? = null) {
    var selected by rememberSaveable { mutableStateOf(choice.initialIds.toLongArray()) }
    AlertDialog(onDismissRequest = { if (choice.enabled) onDismiss() }, title = { Text("Définir la catégorie") },
        text = {
            ShelfChoiceRows(choice, selected) { selected = it }
        }, confirmButton = {
            Row {
                if (onManage != null) {
                    TextButton(enabled = choice.enabled, onClick = { onDismiss(); onManage() }) { Text("Modifier") }
                    Spacer(Modifier.weight(1f))
                }

                TextButton(enabled = choice.enabled, onClick = onDismiss) { Text("Annuler") }
                TextButton(enabled = choice.enabled, onClick = { onConfirm(selected.toSet()) }) { Text("OK") }
            }
        })
}

@Composable
private fun ShelfChoiceRows(choice: ShelfChoice, selected: LongArray, select: (LongArray) -> Unit) {
    LazyColumn {
        items(choice.shelves, key = { it.id }) { shelf ->
            val checked = shelf.id in selected
            val toggle = {
                select(if (checked) selected.filterNot { it == shelf.id }.toLongArray() else selected + shelf.id)
            }

            CheckboxItem(shelf.name, checked, onClick = toggle.takeIf { choice.enabled })
        }

        if (choice.shelves.isEmpty()) item { Text("Aucune étagère") }
        choice.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
    }
}
