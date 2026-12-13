package com.novelrealm.mobile.core.ui.shelfchoice

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.settingsitem.RadioItem
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve

internal class ShelfDestinationChoice(shelves: List<ShelfRowResponse>, preference: ShelfPreferenceResponse?) {
    private val unshelved = ShelfPreferenceResponse(null, ShelfDestinationType.UNCATEGORIZED)
    val selected = preference ?: unshelved
    val entries = buildMap {
        put(unshelved, UiText.Resource(R.string.ui_shelf_destination_none_label))
        put(ShelfPreferenceResponse(null, ShelfDestinationType.ASK),
            UiText.Resource(R.string.ui_shelf_destination_ask_label))
        shelves.forEach { put(ShelfPreferenceResponse(it.id, ShelfDestinationType.CATEGORY), UiText.Raw(it.name)) }
    }

}

@Composable
internal fun ShelfDestinationPicker(choice: ShelfDestinationChoice, onChoose: (ShelfPreferenceResponse) -> Unit,
    onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_shelf_destination_title)) }, text = {
        LazyColumn(Modifier.selectableGroup()) {
            choice.entries.forEach { (value, label) ->
                item(key = value.categoryId?.toString() ?: value.mode.name) {
                    RadioItem(label.resolve(), value == choice.selected) { onChoose(value) }
                }
            }
        }
    }, confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}
