package com.novelrealm.mobile.feature.account.deletion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation

internal fun confirmsDeletion(typed: String, pseudo: String): Boolean = pseudo.isNotBlank() && typed.trim() == pseudo

@Composable
internal fun DeleteAccountDialog(pseudo: String, isDeleting: Boolean, events: NrConfirmEvents,
    error: String? = null) {
    var input by rememberSaveable(pseudo, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    NrConfirmDialog(NrConfirmation(stringResource(R.string.account_delete_confirm),
        stringResource(R.string.account_delete_warning_message), stringResource(R.string.common_delete),
        destructive = true, requiredText = pseudo, input = input, busy = isDeleting, error = error),
        events.copy(onInput = { value ->
            input = if (confirmsDeletion(value.text, pseudo) && value.text != pseudo) {
                TextFieldValue(pseudo, TextRange(pseudo.length))
            } else value
        }))
}
