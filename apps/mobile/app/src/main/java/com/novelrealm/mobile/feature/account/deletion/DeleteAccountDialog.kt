package com.novelrealm.mobile.feature.account.deletion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation

internal fun confirmsDeletion(typed: String, pseudo: String): Boolean = pseudo.isNotBlank() && typed.trim() == pseudo

@Composable
internal fun DeleteAccountDialog(pseudo: String, isDeleting: Boolean, events: NrConfirmEvents,
    error: String? = null) {
    var input by rememberSaveable(pseudo, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    NrConfirmDialog(NrConfirmation("Supprimer votre compte ?",
        "Votre profil, votre bibliothèque, votre historique et vos publications seront définitivement supprimés.",
        "Supprimer", destructive = true, requiredText = pseudo, input = input, busy = isDeleting, error = error),
        events.copy(onInput = { value ->
            input = if (confirmsDeletion(value.text, pseudo) && value.text != pseudo) {
                TextFieldValue(pseudo, TextRange(pseudo.length))
            } else value
        }))
}
