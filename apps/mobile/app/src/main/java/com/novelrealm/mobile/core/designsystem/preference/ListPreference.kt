// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.preference

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.padding

data class ListPreference<T>(val title: String, val entries: Map<T, String>, val options: PreferenceOptions =
    PreferenceOptions())

@Composable
fun <T> ListPreferenceWidget(title: String, value: T, entries: Map<T, String>, onValueChange: (T) -> Unit) {
    ListPreferenceWidget(ListPreference(title, entries), value, onValueChange)
}

@Composable
fun <T> ListPreferenceWidget(preference: ListPreference<T>, value: T, onValueChange: (T) -> Unit,
    modifier: Modifier = Modifier) {
    val (title, entries, options) = preference
    var open by rememberSaveable { mutableStateOf(false) }
    TextPreferenceWidget(title, modifier, options.copy(subtitle = options.subtitle ?: entries[value])) { open = true }

    if (open) {
        AlertDialog(onDismissRequest = { open = false }, title = { Text(title) }, text = {
            LazyColumn(Modifier.selectableGroup()) {
                entries.forEach { (key, label) ->
                    item {
                        DialogRow(label, key == value) {
                            open = false
                            onValueChange(key)
                        }
                    }
                }
            }
        }, confirmButton = { TextButton({ open = false }) { Text(stringResource(R.string.common_cancel)) } })
    }
}

/** Mihon's choice in a dialog: the radio button at the edge of the dialog, the label after it. */
@Composable
private fun DialogRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(Modifier.clip(MaterialTheme.shapes.small).selectable(selected, role = Role.RadioButton) {
        if (!selected) onSelect()
    }.fillMaxWidth().minimumInteractiveComponentSize(), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null)
        Text(label, Modifier.padding(start = MaterialTheme.padding.large), style = MaterialTheme.typography.bodyLarge)
    }
}
