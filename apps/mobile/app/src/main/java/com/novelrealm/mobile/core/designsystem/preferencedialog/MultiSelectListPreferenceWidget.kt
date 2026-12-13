// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.preferencedialog

import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem

@Composable
fun MultiSelectListPreferenceWidget(title: String, selected: Set<String>, entries: Map<String, String>,
    onChange: (Set<String>) -> Unit) {
    var draft by rememberSaveable { mutableStateOf<List<String>?>(null) }
    TextPreferenceWidget(title, options = PreferenceOptions(subtitle = entries.filterKeys {
        it in selected }.values.joinToString()), onPreferenceClick = { draft = selected.toList() })
    draft?.let { choices ->
        AlertDialog(onDismissRequest = { draft = null }, title = { Text(title) }, text = {
            LazyColumn {
                entries.forEach { (key, label) ->
                    item(key) {
                        CheckboxItem(label, key in choices) {
                            draft = if (key in choices) choices - key else choices + key
                        }
                    }
                }
            }
        }, dismissButton = { TextButton({ draft = null }) { Text(stringResource(R.string.common_cancel)) } },
            confirmButton = {
            TextButton({ draft = null; onChange(choices.toSet()) }) { Text(stringResource(R.string.common_apply)) }
        })
    }
}
