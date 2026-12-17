// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.preferencedialog

import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget

@Composable
fun EditTextPreferenceWidget(title: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }

    TextPreferenceWidget(title, modifier, options = PreferenceOptions(subtitle = value), onPreferenceClick = {
        open = true
    })

    if (!open) return

    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(value)) }
    val prompt = NrConfirmation(title, "", stringResource(R.string.common_save), field = NrFieldModel(draft, title),
        enabled = draft.text != value)

    NrConfirmDialog(prompt, NrConfirmEvents(onConfirm = {
        open = false
        onChange(draft.text)
    }, onCancel = { open = false }, onInput = { draft = it }))
}
