package com.novelrealm.mobile.core.ui.shelfchoice

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.core.designsystem.settingsitem.RadioItem

internal class ShelfDestinationChoice(shelves: List<ShelfRowResponse>, preference: ShelfPreferenceResponse?) {
    private val unshelved = ShelfPreferenceResponse(null, ShelfDestinationType.UNCATEGORIZED)
    val selected = preference ?: unshelved
    val entries = buildMap {
        put(unshelved, "Sans étagère")
        put(ShelfPreferenceResponse(null, ShelfDestinationType.ASK), "Toujours demander")
        shelves.forEach { put(ShelfPreferenceResponse(it.id, ShelfDestinationType.CATEGORY), it.name) }
    }

    companion object {
        const val TITLE = "Étagère de destination"
    }
}

@Composable
internal fun ShelfDestinationPicker(choice: ShelfDestinationChoice, onChoose: (ShelfPreferenceResponse) -> Unit,
    onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(ShelfDestinationChoice.TITLE) }, text = {
        LazyColumn(Modifier.selectableGroup()) {
            choice.entries.forEach { (value, label) ->
                item(key = value.categoryId?.toString() ?: value.mode.name) {
                    RadioItem(label, value == choice.selected) { onChoose(value) }
                }
            }
        }
    }, confirmButton = { TextButton(onDismiss) { Text("Annuler") } })
}
