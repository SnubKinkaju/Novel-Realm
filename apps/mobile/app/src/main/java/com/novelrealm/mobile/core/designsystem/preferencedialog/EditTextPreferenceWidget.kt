// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.preferencedialog

import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget

@Composable
fun EditTextPreferenceWidget(title: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    TextPreferenceWidget(title, modifier, options = PreferenceOptions(subtitle = value), onPreferenceClick = { draft =
        value })
    draft?.let { text ->
        AlertDialog(onDismissRequest = { draft = null }, title = { Text(title) }, text = {
            OutlinedTextField(text, { draft = it }, label = { Text(title) }, singleLine = true)
        }, dismissButton = { TextButton({ draft = null }) { Text(stringResource(R.string.common_cancel)) } },
            confirmButton = {
            TextButton({ draft = null; onChange(text) }) { Text(stringResource(R.string.common_save)) }
        })
    }
}
