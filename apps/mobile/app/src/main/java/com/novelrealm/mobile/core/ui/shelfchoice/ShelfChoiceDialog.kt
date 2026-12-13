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
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.choice.NrCheckRow
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceRow

@Composable
internal fun ShelfChoiceDialog(choice: ShelfChoice, onConfirm: (ShelfDraft) -> Unit, onDismiss: () -> Unit,
    onManage: (() -> Unit)? = null) {
    var present by rememberSaveable { mutableStateOf(choice.added.toLongArray()) }
    var absent by rememberSaveable { mutableStateOf(longArrayOf()) }
    val ids = choice.shelves.map { it.id }.toSet()
    val draft = ShelfDraft(present.filter { it in ids }, absent.filter { it in ids })
    AlertDialog(onDismissRequest = { if (choice.enabled) onDismiss() },
        title = { Text(stringResource(R.string.ui_shelf_choice_title)) },
        text = {
            ShelfChoiceRows(choice, draft) { next ->
                present = next.present.toLongArray()
                absent = next.absent.toLongArray()
            }
        }, confirmButton = {
            Row {
                if (onManage != null) {
                    TextButton(enabled = choice.enabled,
                        onClick = { onDismiss(); onManage() }) { Text(stringResource(R.string.common_edit)) }
                    Spacer(Modifier.weight(1f))
                }

                TextButton(enabled = choice.enabled,
                    onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
                TextButton(enabled = choice.enabled && choice.shelves.isNotEmpty(), onClick = { onConfirm(draft) }) {
                    Text(stringResource(R.string.ui_shelf_confirm_label))
                }
            }
        })
}

@Composable
private fun ShelfChoiceRows(choice: ShelfChoice, draft: ShelfDraft, change: (ShelfDraft) -> Unit) {
    LazyColumn {
        items(choice.shelves, key = { it.id }) { shelf ->
            val original = choice.original(shelf.id)

            NrCheckRow(NrChoiceRow(shelf.name, enabled = choice.enabled), draft.stateOf(shelf.id, original),
                { change(draft.toggle(shelf.id, original)) })
        }

        if (choice.shelves.isEmpty()) item { Text(stringResource(R.string.ui_shelf_choice_empty)) }
        choice.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
    }
}
