package com.novelrealm.mobile.feature.account.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldKind
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.field.NrTextField
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

@Composable
internal fun PasswordSection(state: AccountUiState, onFormChange: (PasswordForm) -> Unit, onSubmit: () -> Unit,
    modifier: Modifier = Modifier) {
    val form = state.passwordForm
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        val current = NrFieldModel(TextFieldValue(form.currentPassword), "Mot de passe actuel", NrFieldKind.Password,
            error = state.passwordError, readOnly = state.isChangingPassword, clearable = false,
            imeAction = ImeAction.Next, autofill = ContentType.Password)
        val updated = current.copy(value = TextFieldValue(form.newPassword), label = "Nouveau mot de passe",
            error = newPasswordError(form),
            autofill = ContentType.NewPassword)
        val confirmation = updated.copy(value = TextFieldValue(form.confirmation), label = "Confirmer le mot de passe",
            error = "Les mots de passe diffèrent.".takeIf { form.isConfirmationMismatched }, imeAction = ImeAction.Done)
        PasswordField(current, { onFormChange(form.copy(currentPassword = it)) })
        PasswordField(updated, { onFormChange(form.copy(newPassword = it)) })
        PasswordField(confirmation, { onFormChange(form.copy(confirmation = it)) },
            done = { if (state.canChangePassword) onSubmit() })

        val status = when {
            state.isChangingPassword -> NrButtonStatus.Loading
            state.canChangePassword -> NrButtonStatus.Ready
            else -> NrButtonStatus.Disabled
        }

        NrButton(NrButtonSpec("Enregistrer", state = status), onSubmit, Modifier.align(Alignment.End))

        var help by rememberSaveable { mutableStateOf(false) }
        val recovery = "La réinitialisation par e-mail est indisponible. Contactez l’équipe NovelRealm."
        NrListRow(NrRowSpec("Mot de passe oublié ?", supporting = recovery.takeIf { help },
            onClick = { help = !help }))
    }
}

private fun newPasswordError(form: PasswordForm): String? = when {
    form.isNewPasswordTooShort -> "$PASSWORD_MIN_LENGTH caractères minimum"
    form.isNewPasswordTooLong -> "72 caractères au plus, moins avec des accents"
    else -> null
}

@Composable
private fun PasswordField(model: NrFieldModel, change: (String) -> Unit, done: (() -> Unit)? = null) {
    var field by remember { mutableStateOf(model.value) }
    val value = if (field.text == model.value.text) field else model.value
    val keyboard = if (done == null) KeyboardActions.Default else KeyboardActions(onDone = { done() })
    NrTextField(model.copy(value = value), NrFieldEvents({ next ->
        field = next
        change(next.text)
    }, keyboard))
}
